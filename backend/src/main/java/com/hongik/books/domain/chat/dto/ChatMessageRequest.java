package com.hongik.books.domain.chat.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ChatMessageRequest {
    private Long roomId;
    private String message;
}
