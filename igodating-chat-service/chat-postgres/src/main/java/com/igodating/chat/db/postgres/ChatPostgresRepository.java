package com.igodating.chat.db.postgres;

import com.igodating.chat.api.ChatType;
import com.igodating.chat.api.request.ChatCreateRequest;
import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.api.request.GetChatRequest;
import com.igodating.chat.api.request.GetChatsByPageRequest;
import com.igodating.chat.api.request.GetMessagesByPageRequest;
import com.igodating.chat.db.api.ChatRepository;
import com.igodating.chat.db.api.ChatRestrictionDto;
import com.igodating.chat.db.api.ChatRestrictionType;
import com.igodating.chat.db.api.dto.ChatDto;
import com.igodating.chat.db.api.dto.ChatInfoByUserDto;
import com.igodating.chat.db.api.dto.ChatMemberCreateDto;
import com.igodating.chat.db.api.dto.ChatMemberDto;
import com.igodating.chat.db.api.dto.ChatPaginationDto;
import com.igodating.chat.db.api.dto.MessageDto;
import com.igodating.commons.dto.Page;
import com.igodating.commons.postgre_repostiry.AbstractDbRepository;
import com.igodating.commons.postgre_repostiry.ArraySqlValue;
import jakarta.persistence.EntityNotFoundException;
import kr.pe.kwonnam.freemarkerdynamicqlbuilder.DynamicQuery;
import kr.pe.kwonnam.freemarkerdynamicqlbuilder.FreemarkerDynamicQlBuilder;
import org.postgresql.util.PGInterval;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.EmptySqlParameterSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Transactional(readOnly = true)
public class ChatPostgresRepository extends AbstractDbRepository implements ChatRepository {

    private final FreemarkerDynamicQlBuilder freemarkerDynamicQlBuilder;

    public ChatPostgresRepository(NamedParameterJdbcTemplate jdbcTemplate, JsonMapper objectMapper, FreemarkerDynamicQlBuilder freemarkerDynamicQlBuilder) {
        super(jdbcTemplate, objectMapper);
        this.freemarkerDynamicQlBuilder = freemarkerDynamicQlBuilder;
    }

    private final RowMapper<MessageDto> MAPPER_MESSAGE_DTO = (rs, j) -> {
        final ChatMemberDto creator = ChatMemberDto.builder()
                .id(rs.getLong("creator_id"))
                .userId(rs.getLong("creator_user_id"))
                .fullName(rs.getString("creator_name"))
                .chatId(rs.getLong("chat_id"))
                .kicked(rs.getBoolean("creator_kicked"))
                .build();

        return MessageDto.builder()
                .id(rs.getLong("id"))
                .messageText(rs.getString("message"))
                .creator(creator)
                .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                .updatedAt(rs.getObject("updated_at", OffsetDateTime.class))
                .build();
    };

    private final RowMapper<ChatPaginationDto> MAPPER_CHAT_PAGINATION_DTO = (rs, j) -> {
        final long chatId = rs.getLong("id");
        return ChatPaginationDto.builder()
                .id(chatId)
                .title(rs.getString("title"))
                .type(ChatType.valueOf(rs.getString("type")))
                .lastMessage(this.mapLastMessage(rs, chatId))
                .chatMembers(this.mapChatMembers(rs, chatId))
                .build();
    };

    @Override
    @Transactional
    public Long createChat(ChatCreateRequest request) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource()
                .addValue("title", request.getTitle())
                .addValue("type", request.getType().name());
        return this.jdbcTemplate.queryForObject("""
                insert into chats (title, type)
                values (:title, :type)
                returning id
                """, parameterSource, Long.class);
    }

    @Override
    @Transactional
    public boolean updateCreator(long chatId, long chatMemberId) {
        return this.jdbcTemplate.update("""
                update chats
                set creator_id = :chatMemberId
                where id = :chatId
                """, new MapSqlParameterSource("chatMemberId", chatMemberId)
                .addValue("chatId", chatId)) == 1;
    }

    @Override
    public Optional<ChatType> getChatType(long chatId) {
        return this.jdbcTemplate.queryForList("""
                        select type
                        from chats
                        where id = :chatId
                        """, new MapSqlParameterSource("chatId", chatId), String.class)
                .stream()
                .findFirst()
                .map(ChatType::valueOf);
    }

    @Override
    public Optional<Long> findPrivateChat(long userId, long opponentId) {
        return this.jdbcTemplate.queryForList("""
                        select c.id
                        from chats c
                        join chat_members me on me.chat_id = c.id and me.user_id = :userId and not me.kicked
                        join chat_members opponent on opponent.chat_id = c.id and opponent.user_id = :opponentId and not opponent.kicked
                        where c.type = :type
                        order by c.id
                        limit 1
                        """, new MapSqlParameterSource("userId", userId)
                        .addValue("opponentId", opponentId)
                        .addValue("type", ChatType.PRIVATE.name()), Long.class)
                .stream()
                .findFirst();
    }

    @Override
    public ChatDto getById(long chatId, GetChatRequest request, long messagesLimit) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource("chatId", chatId)
                .addValue("userId", request.getUserId(), Types.BIGINT)
                .addValue("messagesLimit", messagesLimit);
        final ChatDto chat = this.jdbcTemplate.query("""
                        select id, title, type
                        from chats
                        where id = :chatId
                        """, parameterSource, (rs, i) -> ChatDto.builder()
                        .id(rs.getLong("id"))
                        .title(rs.getString("title"))
                        .type(ChatType.valueOf(rs.getString("type")))
                        .messages(new ArrayList<>())
                        .unreadMessages(new ArrayList<>())
                        .build())
                .stream()
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Chat " + chatId + " not found"));

        // Everything the reader has not read yet, plus the latest messages they have.
        this.jdbcTemplate.query("""
                with reader as (
                    select id from chat_members
                    where chat_id = :chatId and user_id = :userId
                )
                (select m.id, m.message, m.chat_id, m.created_at, m.updated_at,
                        cm.id as creator_id, cm.user_id as creator_user_id, cm.user_name as creator_name, cm.kicked as creator_kicked,
                        false as read
                 from messages m
                 join unread_messages um on um.message_id = m.id and um.member_id = (select id from reader)
                 join chat_members cm on cm.id = m.chat_member_id
                 where m.chat_id = :chatId)
                union all
                (select m.id, m.message, m.chat_id, m.created_at, m.updated_at,
                        cm.id as creator_id, cm.user_id as creator_user_id, cm.user_name as creator_name, cm.kicked as creator_kicked,
                        true as read
                 from messages m
                 join chat_members cm on cm.id = m.chat_member_id
                 where m.chat_id = :chatId
                   and not exists (select 1 from unread_messages um
                                   where um.message_id = m.id and um.member_id = (select id from reader))
                 order by m.id desc
                 limit :messagesLimit)
                order by id
                """, parameterSource, rs -> {
            final MessageDto message = MAPPER_MESSAGE_DTO.mapRow(rs, rs.getRow());
            if (rs.getBoolean("read")) {
                chat.getMessages().add(message);
            } else {
                chat.getUnreadMessages().add(message);
            }
        });
        return chat;
    }

    @Override
    public Page<ChatPaginationDto> getByPage(GetChatsByPageRequest request) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource(this.paginationToValueParam(request.getPaginationRequest()))
                .addValue("type", Optional.ofNullable(request.getType())
                        .map(Enum::name)
                        .orElse(null))
                .addValue("userId", request.getUserId());
        return pageQuery(MAPPER_CHAT_PAGINATION_DTO, parameterSource, this.freemarkerDynamicQlBuilder, "getChatsByPage")
                .setCurrentPage(request.getPaginationRequest().getNum());
    }

    @Override
    @Transactional
    public MessageDto createMessage(long chatId, CreateMessageRequest request) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource()
                .addValue("message", request.getMessageText())
                .addValue("chatId", chatId)
                .addValue("userId", request.getUserId());
        return this.jdbcTemplate.queryForObject("""
                with author as (
                    select cm.id,
                           cm.user_id,
                           cm.user_name,
                           cm.kicked
                    from chat_members cm
                    where cm.user_id = :userId and cm.chat_id = :chatId and not cm.kicked
                )
                insert into messages (message, chat_id, chat_member_id)
                values (:message, :chatId, (select id from author))
                returning id, message, chat_id,
                    (select id from author) as creator_id,
                    (select user_id from author) as creator_user_id,
                    (select user_name from author) as creator_name,
                    (select kicked from author) as creator_kicked,
                    created_at, updated_at
                """, parameterSource, MAPPER_MESSAGE_DTO);
    }

    @Override
    public Page<MessageDto> getMessagesByPage(GetMessagesByPageRequest request) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource(this.paginationToValueParam(request.getPaginationRequest()))
                .addValue("chatId", request.getChatId());
        return pageQuery(MAPPER_MESSAGE_DTO, parameterSource, this.freemarkerDynamicQlBuilder, "getMessagesByPage")
                .setCurrentPage(request.getPaginationRequest().getNum());
    }

    @Override
    @Transactional
    public Long addChatMember(long chatId, ChatMemberCreateDto dto) {
        return this.jdbcTemplate.queryForObject(ADD_CHAT_MEMBER_SQL + " returning id",
                this.chatMemberParameters(chatId, dto), Long.class);
    }

    @Override
    @Transactional
    public boolean addChatMembers(long chatId, Collection<ChatMemberCreateDto> createDtoList) {
        final MapSqlParameterSource[] sqlParameterSources = createDtoList.stream()
                .map(createDto -> this.chatMemberParameters(chatId, createDto))
                .toArray(MapSqlParameterSource[]::new);
        return this.jdbcTemplate.batchUpdate(ADD_CHAT_MEMBER_SQL, sqlParameterSources).length == createDtoList.size();
    }

    // A user who left the chat earlier comes back as the same member, with the name refreshed.
    private static final String ADD_CHAT_MEMBER_SQL = """
            insert into chat_members (user_id, chat_id, user_name)
            values (:userId, :chatId, :userName)
            on conflict (user_id, chat_id) do update
            set kicked = false, user_name = excluded.user_name, updated_at = now()
            """;

    private MapSqlParameterSource chatMemberParameters(long chatId, ChatMemberCreateDto dto) {
        return new MapSqlParameterSource("chatId", chatId)
                .addValue("userId", dto.getUserId())
                .addValue("userName", dto.getUserName());
    }

    @Override
    public Set<Long> getMembersByChatId(long chatId) {
        return new HashSet<>(this.jdbcTemplate.queryForList("""
                select user_id
                from chat_members
                where chat_id = :chatId and not kicked
                """, new MapSqlParameterSource("chatId", chatId), Long.class));
    }

    @Override
    @Transactional
    public boolean leaveChat(long chatId, long userId) {
        final MapSqlParameterSource parameterSource = new MapSqlParameterSource("chatId", chatId)
                .addValue("userId", userId);
        // The member row stays so the messages written before keep their author.
        final boolean left = this.jdbcTemplate.update("""
                update chat_members
                set kicked = true, updated_at = now()
                where chat_id = :chatId and user_id = :userId and not kicked
                """, parameterSource) == 1;
        if (left) {
            this.jdbcTemplate.update("""
                    delete from unread_messages
                    where member_id = (select id from chat_members where chat_id = :chatId and user_id = :userId)
                    """, parameterSource);
        }
        return left;
    }

    @Override
    @Transactional
    public void lockChatMember(long chatId, long userId) {
        this.jdbcTemplate.queryForList("""
                select id
                from chat_members
                where chat_id = :chatId and user_id = :userId
                for no key update
                """, new MapSqlParameterSource("chatId", chatId)
                .addValue("userId", userId), Long.class);
    }

    @Override
    @Transactional
    public boolean readMessages(long chatId, long userId, Collection<Long> messageIds) {
        if (messageIds.isEmpty()) {
            return false;
        }
        return this.jdbcTemplate.update("""
                delete from unread_messages um
                where um.member_id = (select id from chat_members where user_id = :userId and chat_id = :chatId)
                  and um.message_id = any(:messageIds)
                """, new MapSqlParameterSource("userId", userId)
                .addValue("messageIds", ArraySqlValue.create(messageIds, Long.class))
                .addValue("chatId", chatId)) > 0;
    }

    @Override
    public Map<ChatType, Long> getAllUnreadMessageCountGroupedByChatType(Long userId) {
        return this.jdbcTemplate.query("""
                select c.type, count(*) as total_by_type
                from unread_messages um
                join chat_members cm on cm.id = um.member_id
                join messages m on m.id = um.message_id
                join chats c on c.id = m.chat_id
                where cm.user_id = :userId
                group by c.type
                """, new MapSqlParameterSource("userId", userId), rs -> {
            final Map<ChatType, Long> type2Count = new EnumMap<>(ChatType.class);
            while (rs.next()) {
                type2Count.put(ChatType.valueOf(rs.getString("type")), rs.getLong("total_by_type"));
            }
            return type2Count;
        });
    }

    @Override
    public List<ChatInfoByUserDto> getChatSummaryByUser(Long userId) {
        final MapSqlParameterSource sqlParameterSource = new MapSqlParameterSource()
                .addValue("userId", userId);
        final DynamicQuery dynamicQuery = this.freemarkerDynamicQlBuilder.buildQuery("getChatSummary", sqlParameterSource.getValues());
        return this.jdbcTemplate.getJdbcOperations().query(dynamicQuery.getQueryString(), (rs, i) -> {
            final long chatId = rs.getLong("id");
            return ChatInfoByUserDto.builder()
                    .chatTitle(rs.getString("title"))
                    .chatType(ChatType.valueOf(rs.getString("type")))
                    .id(chatId)
                    .lastMessage(this.mapLastMessage(rs, chatId))
                    .chatMembers(this.mapChatMembers(rs, chatId))
                    .unreadMessages(rs.getInt("unread_messages"))
                    .build();
        }, dynamicQuery.getQueryParameterArray());
    }

    @Override
    public int getCountMessageByDuration(Duration duration, long chatId, long userId) {
        return this.jdbcTemplate.queryForObject("""
                select count(*)
                from messages m
                join chat_members cm on m.chat_member_id = cm.id
                where m.chat_id = :chatId and cm.user_id = :userId
                and (:duration::interval is null or m.created_at > now() - :duration::interval)
                """, new MapSqlParameterSource("chatId", chatId)
                .addValue("userId", userId)
                .addValue("duration", Optional.ofNullable(duration).map(Duration::toString).orElse(null), Types.OTHER), Integer.class);
    }

    @Override
    public Set<ChatRestrictionDto> getChatRestrictions() {
        return this.jdbcTemplate.query("""
                select id,
                       type,
                       duration,
                       "limit",
                       active
                from chat_restrictions
                """, EmptySqlParameterSource.INSTANCE, rs -> {
            Set<ChatRestrictionDto> restrictions = new HashSet<>();
            while (rs.next()) {
                final ChatRestrictionDto chatRestriction = ChatRestrictionDto.builder()
                        .id(rs.getLong("id"))
                        .type(ChatRestrictionType.valueOf(rs.getString("type")))
                        .limit(rs.getInt("limit"))
                        .active(rs.getBoolean("active"))
                        .duration(mapFromInterval(rs.getObject("duration", PGInterval.class)))
                        .build();
                restrictions.add(chatRestriction);
            }
            return restrictions;
        });
    }

    private MessageDto mapLastMessage(ResultSet rs, long chatId) throws SQLException {
        final Long lastMessageId = rs.getObject("message_id", Long.class);
        if (lastMessageId == null) {
            return null;
        }
        final ChatMemberDto creator = ChatMemberDto.builder()
                .id(rs.getLong("message_creator_id"))
                .userId(rs.getLong("message_creator_user_id"))
                .fullName(rs.getString("creator_name"))
                .chatId(chatId)
                .kicked(rs.getBoolean("creator_kicked"))
                .build();
        return MessageDto.builder()
                .id(lastMessageId)
                .messageText(rs.getString("message"))
                .creator(creator)
                .createdAt(rs.getObject("message_created_at", OffsetDateTime.class))
                .updatedAt(rs.getObject("message_updated_at", OffsetDateTime.class))
                .build();
    }

    private List<ChatMemberDto> mapChatMembers(ResultSet rs, long chatId) {
        final List<Long> memberIds = getListArray(rs, "member_ids", Long.class);
        final List<Long> memberUserIds = getListArray(rs, "member_user_ids", Long.class);
        final List<String> memberNames = getListArray(rs, "member_names", String.class);
        final List<Boolean> memberKicked = getListArray(rs, "member_kicked", Boolean.class);

        final List<ChatMemberDto> chatMembers = new ArrayList<>(memberIds.size());
        for (int i = 0; i < memberIds.size(); i++) {
            chatMembers.add(ChatMemberDto.builder()
                    .id(memberIds.get(i))
                    .userId(memberUserIds.get(i))
                    .fullName(memberNames.get(i))
                    .chatId(chatId)
                    .kicked(memberKicked.get(i))
                    .build());
        }
        return chatMembers;
    }
}
