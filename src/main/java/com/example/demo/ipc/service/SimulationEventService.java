package com.example.demo.ipc.service;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 模拟事件服务 - 管理各IPC模拟器的事件队列和SSE推送
 * 每个模拟器类型独立维护事件列表和SSE连接
 */
@Service
public class SimulationEventService {

    // 每种模拟器类型的事件队列
    private final Map<String, List<String>> eventQueues = new ConcurrentHashMap<>();
    // 每种模拟器类型的SSE连接列表
    private final Map<String, List<SseEmitter>> emitterMap = new ConcurrentHashMap<>();

    // 模拟器类型常量
    public static final String PIPE = "pipe";
    public static final String MESSAGE_QUEUE = "message_queue";
    public static final String SHARED_MEMORY = "shared_memory";
    public static final String SEMAPHORE = "semaphore";
    public static final String SOCKET = "socket";

    public SimulationEventService() {
        // 初始化各模拟器的事件队列
        for (String type : new String[]{PIPE, MESSAGE_QUEUE, SHARED_MEMORY, SEMAPHORE, SOCKET}) {
            eventQueues.put(type, new CopyOnWriteArrayList<>());
            emitterMap.put(type, new CopyOnWriteArrayList<>());
        }
    }

    /**
     * 发布事件 - 供模拟器调用
     */
    public void publish(String simulationType, String event) {
        List<String> queue = eventQueues.get(simulationType);
        if (queue != null) {
            queue.add(event);
        }
        // 推送到所有SSE客户端
        pushToEmitters(simulationType, event);
    }

    /**
     * 获取回调函数 - 供模拟器作为日志回调使用
     */
    public Consumer<String> createCallback(String simulationType) {
        return event -> publish(simulationType, event);
    }

    /**
     * 创建SSE连接
     */
    public SseEmitter createEmitter(String simulationType) {
        SseEmitter emitter = new SseEmitter(0L); // 永不超时
        List<SseEmitter> emitters = emitterMap.get(simulationType);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));

        // 发送初始连接成功事件
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("{\"status\":\"connected\",\"type\":\"" + simulationType + "\"}"));
        } catch (IOException e) {
            emitters.remove(emitter);
        }

        return emitter;
    }

    /**
     * 获取历史事件列表
     */
    public List<String> getEvents(String simulationType) {
        return eventQueues.get(simulationType);
    }

    /**
     * 清空事件队列
     */
    public void clearEvents(String simulationType) {
        List<String> queue = eventQueues.get(simulationType);
        if (queue != null) {
            queue.clear();
        }
    }

    /**
     * 推送事件到所有SSE客户端
     */
    private void pushToEmitters(String simulationType, String event) {
        List<SseEmitter> emitters = emitterMap.get(simulationType);
        if (emitters == null || emitters.isEmpty()) return;

        String jsonEvent = "{\"time\":\"" +
                java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
                + "\",\"message\":\"" + escapeJson(event) + "\"}";

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("simulation-event")
                        .data(jsonEvent));
            } catch (IOException e) {
                emitters.remove(emitter);
            }
        }
    }

    /**
     * JSON转义
     */
    private String escapeJson(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}