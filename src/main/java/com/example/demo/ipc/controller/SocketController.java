package com.example.demo.ipc.controller;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.service.SimulationEventService;
import com.example.demo.ipc.simulation.SocketSimulator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 套接字(Socket)通信 REST Controller
 */
@RestController
@RequestMapping(value = "/api/socket", produces = "application/json;charset=UTF-8")
public class SocketController {

    @Autowired
    private SimulationEventService eventService;

    private final SocketSimulator simulator = new SocketSimulator();

    public SocketController() {
        simulator.init();
    }

    @PostMapping("/start")
    public Map<String, Object> start() {
        eventService.clearEvents(SimulationEventService.SOCKET);
        String result = simulator.start(eventService.createCallback(SimulationEventService.SOCKET));
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop() {
        String result = simulator.stop();
        return Map.of("success", true, "message", result);
    }

    @PostMapping("/send")
    public Map<String, Object> send(@RequestBody Map<String, String> body) {
        if (body == null) {
            return Map.of("success", false, "message", "错误：请求体不能为空");
        }
        
        String message = body.getOrDefault("message", "");
        if (message == null || message.trim().isEmpty()) {
            return Map.of("success", false, "message", "错误：消息内容不能为空");
        }
        if (message.length() > 200) {
            return Map.of("success", false, "message", "错误：消息内容过长（最大200字符）");
        }
        
        String result = simulator.manualSend(message.trim());
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("running", simulator.isRunning());
        status.put("serverProcess", processToMap(simulator.getServerProcess()));
        status.put("clientProcess", processToMap(simulator.getClientProcess()));
        status.put("port", simulator.getPort());

        String serverState = simulator.getServerProcess().getState().getDisplayName();
        String clientState = simulator.getClientProcess().getState().getDisplayName();
        if ("运行".equals(serverState) && "运行".equals(clientState)) {
            status.put("connectionState", "已连接");
        } else if ("终止".equals(serverState) && "终止".equals(clientState)) {
            status.put("connectionState", "已关闭");
        } else {
            status.put("connectionState", "正在建立");
        }
        return status;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventService.createEmitter(SimulationEventService.SOCKET);
    }

    @GetMapping("/logs")
    public Map<String, Object> logs() {
        List<String> events = eventService.getEvents(SimulationEventService.SOCKET);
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