package com.example.demo.ipc.controller;

import com.example.demo.ipc.model.Message;
import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.service.SimulationEventService;
import com.example.demo.ipc.simulation.MessageQueueSimulator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 消息队列(Message Queue)通信 REST Controller
 */
@RestController
@RequestMapping(value = "/api/message-queue", produces = "application/json;charset=UTF-8")
public class MessageQueueController {

    @Autowired
    private SimulationEventService eventService;

    private final MessageQueueSimulator simulator = new MessageQueueSimulator();

    public MessageQueueController() {
        simulator.init();
    }

    @PostMapping("/start")
    public Map<String, Object> start() {
        eventService.clearEvents(SimulationEventService.MESSAGE_QUEUE);
        String result = simulator.start(eventService.createCallback(SimulationEventService.MESSAGE_QUEUE));
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop() {
        String result = simulator.stop();
        return Map.of("success", true, "message", result);
    }

    @PostMapping("/send")
    public Map<String, Object> send(@RequestBody Map<String, Object> body) {
        if (body == null) {
            return Map.of("success", false, "message", "错误：请求体不能为空");
        }
        
        String content = (String) body.getOrDefault("content", "");
        if (content == null || content.trim().isEmpty()) {
            return Map.of("success", false, "message", "错误：消息内容不能为空");
        }
        if (content.length() > 200) {
            return Map.of("success", false, "message", "错误：消息内容过长（最大200字符）");
        }
        
        int priority;
        try {
            priority = Integer.parseInt(body.getOrDefault("priority", 5).toString());
        } catch (NumberFormatException e) {
            return Map.of("success", false, "message", "错误：优先级必须是整数");
        }
        if (priority < 0 || priority > 10) {
            return Map.of("success", false, "message", "错误：优先级必须在0-10之间");
        }
        
        String result = simulator.manualSend(content.trim(), priority);
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/receive")
    public Map<String, Object> receive() {
        String result = simulator.manualReceive();
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("running", simulator.isRunning());
        status.put("senderProcess", processToMap(simulator.getSenderProcess()));
        status.put("receiverProcess", processToMap(simulator.getReceiverProcess()));
        status.put("messageCount", simulator.getMessageCount());
        status.put("maxMessages", simulator.getMaxMessages());
        List<Map<String, Object>> messages = new ArrayList<>();
        for (Message msg : simulator.getMessageQueue()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", msg.getId());
            m.put("content", msg.getContent());
            m.put("sender", msg.getSenderName());
            m.put("priority", msg.getPriority());
            messages.add(m);
        }
        status.put("messages", messages);
        status.put("availableMessages", simulator.getAvailableMessages());
        return status;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventService.createEmitter(SimulationEventService.MESSAGE_QUEUE);
    }

    @GetMapping("/logs")
    public Map<String, Object> logs() {
        List<String> events = eventService.getEvents(SimulationEventService.MESSAGE_QUEUE);
        return Map.of("events", events, "count", events.size());
    }

    private Map<String, Object> processToMap(ProcessModel p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId());
        map.put("name", p.getName());
        map.put("state", p.getState().getDisplayName());
        map.put("action", p.getCurrentAction());
        return map;
    }
}