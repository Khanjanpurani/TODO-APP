package org.todo.dto;

import jakarta.validation.constraints.NotBlank;

public class UpdateNoteRequest {

    private String title;
    private String content;
    private String emoji;

    public UpdateNoteRequest() {
    }

    public UpdateNoteRequest(String title, String content, String emoji) {
        this.title = title;
        this.content = content;
        this.emoji = emoji;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getEmoji() {
        return emoji;
    }

    public void setEmoji(String emoji) {
        this.emoji = emoji;
    }
}
