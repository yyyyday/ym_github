package com.example.demo.ipc.model;

/**
 * 消息模型 - 表示进程间传递的消息
 */
public class Message {
    private static int nextId = 1;

    private final int id;
    private final String content;
    private final int senderId;
    private final String senderName;
    private final long timestamp;
    private int priority; // 消息优先级

    public Message(String content, int senderId, String senderName) {
        this.id = nextId++;
        this.content = content;
        this.senderId = senderId;
        this.senderName = senderName;
        this.timestamp = System.currentTimeMillis();
        this.priority = 0;
    }

    public Message(String content, int senderId, String senderName, int priority) {
        this(content, senderId, senderName);
        this.priority = priority;
    }

    public static void resetCounter() {
        nextId = 1;
    }

    public int getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public int getSenderId() {
        return senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    @Override
    public String toString() {
        return String.format("[MSG-%d] 来自 %s: \"%s\" (优先级:%d)",
                id, senderName, content, priority);
    }
}