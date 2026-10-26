package com.igodating.chat.service.service;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;

@Component
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ChatCache {

    ChatService chatService;

    public ChatCache(@Lazy ChatService chatService) {
        this.chatService = chatService;
    }

    // Membership changes are also dropped explicitly; the short lifetime bounds anything that slips past.
    LoadingCache<Long, Set<Long>> chatId2Members = CacheBuilder.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(5))
            .maximumSize(10_000)
            .build(new CacheLoader<>() {
                @Override
                public Set<Long> load(Long chatId) {
                    return chatService.getMembersByChatId(chatId);
                }
            });

    public Set<Long> getMembersByChat(long chatId) {
        final Set<Long> members = chatId2Members.getUnchecked(chatId);
        // A chat with nobody in it may simply not exist yet; remembering that would lock out its future members.
        if (members.isEmpty()) {
            chatId2Members.invalidate(chatId);
        }
        return members;
    }

    /**
     * Drops the chat's members now and once more after commit, since a read in between still sees the old ones.
     */
    public void invalidate(long chatId) {
        chatId2Members.invalidate(chatId);
        AfterCommit.run(() -> chatId2Members.invalidate(chatId));
    }
}
