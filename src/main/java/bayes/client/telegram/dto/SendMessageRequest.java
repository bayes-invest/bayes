package bayes.client.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// Bot API sendMessage (core.telegram.org/bots/api#sendmessage). parse_mode를 두지 않아 본문을 그대로 보낸다
public record SendMessageRequest(
        @JsonProperty("chat_id") String chatId,
        String text) {
}
