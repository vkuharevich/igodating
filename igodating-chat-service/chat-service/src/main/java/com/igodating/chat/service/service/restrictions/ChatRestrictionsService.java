package com.igodating.chat.service.service.restrictions;

import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.api.response.CheckRestrictionsResponse;
import com.igodating.chat.db.api.ChatRepository;
import com.igodating.chat.db.api.ChatRestrictionDto;
import com.igodating.chat.db.api.ChatRestrictionType;
import com.igodating.chat.service.exception.CheckChatRestrictionException;
import com.igodating.chat.service.service.restrictions.strategy.MessagesLimitStrategy;
import com.igodating.chat.service.service.restrictions.strategy.RestrictionCheckResponse;
import com.igodating.chat.service.service.restrictions.strategy.RestrictionStrategy;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ChatRestrictionsService {

    private final ChatRepository chatRepository;
    private final MessageSourceAccessor messageSourceAccessor;
    private final Map<ChatRestrictionType, RestrictionStrategy> type2RestrictionStrategy = new EnumMap<>(ChatRestrictionType.class);
    private final Set<ChatRestrictionDto> restrictions = new HashSet<>();

    @PostConstruct
    public void init() {
        for (ChatRestrictionType type : ChatRestrictionType.values()) {
            RestrictionStrategy strategy = switch (type) {
                case LIMIT_CHAT_MESSAGES -> new MessagesLimitStrategy(chatRepository, messageSourceAccessor);
            };
            type2RestrictionStrategy.put(type, strategy);
        }
        chatRepository.getChatRestrictions().stream()
                .filter(ChatRestrictionDto::isActive)
                .forEach(restrictions::add);
    }


    public CheckRestrictionsResponse check(long chatId, CreateMessageRequest request) {
        final List<String> notPassedRestrictionsMessages = restrictions.stream()
                .map(restriction -> Optional.ofNullable(type2RestrictionStrategy.get(restriction.getType()))
                        .orElseThrow(() -> new CheckChatRestrictionException("Check logic not implemented for type : " + restriction.getType().name()))
                        .check(restriction, chatId, request))
                .filter(x -> !x.isPassed())
                .map(RestrictionCheckResponse::getMessage)
                .toList();
        return notPassedRestrictionsMessages.isEmpty() ? CheckRestrictionsResponse.success() : new CheckRestrictionsResponse(notPassedRestrictionsMessages);
    }
}
