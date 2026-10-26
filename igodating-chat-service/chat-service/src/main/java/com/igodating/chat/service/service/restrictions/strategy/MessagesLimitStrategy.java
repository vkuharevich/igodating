package com.igodating.chat.service.service.restrictions.strategy;

import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.db.api.ChatRepository;
import com.igodating.chat.db.api.ChatRestrictionDto;
import lombok.AllArgsConstructor;
import org.springframework.context.support.MessageSourceAccessor;

import java.util.Optional;

@AllArgsConstructor
public class MessagesLimitStrategy implements RestrictionStrategy {

    private final ChatRepository chatRepository;
    private final MessageSourceAccessor messageSourceAccessor;

    @Override
    public RestrictionCheckResponse check(ChatRestrictionDto restriction, long chatId, CreateMessageRequest request) {
        int countMessageByDuration = this.chatRepository.getCountMessageByDuration(restriction.getDuration(), chatId, request.getUserId());
        boolean passed = countMessageByDuration < restriction.getLimit();
        RestrictionCheckResponse.RestrictionCheckResponseBuilder responseBuilder = RestrictionCheckResponse.builder()
                .passed(passed);
        if (!passed) {
            // Without a period the limit covers the whole chat history.
            final String minutes = Optional.ofNullable(restriction.getDuration())
                    .map(duration -> String.valueOf(Math.max(1, duration.toMinutes())))
                    .orElse("∞");
            responseBuilder.message(messageSourceAccessor.getMessage("chat.restriction.messages-limit",
                    new Object[]{restriction.getLimit(), minutes}));
        }
        return responseBuilder.build();
    }
}
