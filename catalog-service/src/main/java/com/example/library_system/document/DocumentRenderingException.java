package com.example.library_system.document;

public class DocumentRenderingException extends RuntimeException {

    private final String template;

    public DocumentRenderingException(String template, String message, Throwable cause) {
        super(message, cause);
        this.template = template;
    }

    public String getTemplate() {
        return template;
    }
}
