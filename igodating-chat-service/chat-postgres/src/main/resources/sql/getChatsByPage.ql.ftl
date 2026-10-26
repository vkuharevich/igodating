select
<#if onlyCount>
    count(*) as total_count
<#else>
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
    cm.member_kicked
</#if>
from chats c
<#if userId??>
    join chat_members exist_cm on exist_cm.chat_id = c.id and exist_cm.user_id = ${param(userId)} and not exist_cm.kicked
</#if>
<#if !onlyCount>
    left join lateral (select m.id,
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
</#if>
<@ql.where>
    <#if type??>
        and c.type = ${param(type)}
    </#if>
</@ql.where>

<#if !onlyCount>
    order by coalesce(lm.created_at, c.created_at) desc, c.id desc
    LIMIT ${param(limit)} OFFSET ${param(offset)}
</#if>
