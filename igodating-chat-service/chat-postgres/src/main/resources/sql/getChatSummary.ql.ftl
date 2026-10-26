select
    c.id,
    c.title,
    c.type,
    lm.id as message_id,
    lm.message,
    lm.chat_member_id as message_creator_id,
    lm.creator_user_id as message_creator_user_id,
    lm.creator_name,
    lm.creator_kicked,
    lm.created_at as message_created_at,
    lm.updated_at as message_updated_at,
    cm.member_ids,
    cm.member_user_ids,
    cm.member_names,
    cm.member_kicked,
    um.count_messages as unread_messages
from chats c
    join (
        select count(*) as count_messages, m.chat_id
        from unread_messages um
        join messages m on um.message_id = m.id
        join chat_members cm on cm.id = um.member_id
        where cm.user_id = ${param(userId)}
        group by m.chat_id
        ) um on um.chat_id = c.id
    join lateral (select m.id,
                         m.message,
                         m.chat_member_id,
                         cm.user_id as creator_user_id,
                         cm.user_name as creator_name,
                         cm.kicked as creator_kicked,
                         m.created_at,
                         m.updated_at
                  from messages m
                  join chat_members cm on cm.id = m.chat_member_id
                  where m.chat_id = c.id
                  order by m.id desc
                  limit 1) lm on true
    join lateral (select array_agg(cm.id order by cm.id) as member_ids,
                         array_agg(cm.user_id order by cm.id) as member_user_ids,
                         array_agg(cm.user_name order by cm.id) as member_names,
                         array_agg(cm.kicked order by cm.id) as member_kicked
                  from chat_members cm
                  where cm.chat_id = c.id) cm on true
