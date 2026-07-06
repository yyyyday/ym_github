package com.example.demo.ipc.controller;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.service.SimulationEventService;
import com.example.demo.ipc.simulation.PipeSimulator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/**
 * 管道(Pipe)通信 REST Controller
 */
@RestController
@RequestMapping(value = "/api/pipe", produces = "application/json;charset=UTF-8")
public class PipeController {

    @Autowired
    private SimulationEventService eventService;

    private final PipeSimulator simulator = new PipeSimulator();

    public PipeController() {
        simulator.init();
    }

    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody Map<String, Object> body) {
        if (body == null) {
            return Map.of("success", false, "message", "错误：请求体不能为空");
        }
        
        @SuppressWarnings("unchecked")
        List<String> data = (List<String>) body.get("data");
        if (data == null || data.isEmpty()) {
            return Map.of("success", false, "message", "错误：没有提供要写入的数据，请先添加数据");
        }
        
        for (int i = 0; i < data.size(); i++) {
            String item = data.get(i);
            if (item == null || item.trim().isEmpty()) {
                return Map.of("success", false, "message", "错误：第" + (i + 1) + "条数据为空");
            }
            if (item.length() > 100) {
                return Map.of("success", false, "message", "错误：第" + (i + 1) + "条数据过长（最大100字符）");
            }
        }
        
        eventService.clearEvents(SimulationEventService.PIPE);
        String result = simulator.start(data.toArray(new String[0]),
                eventService.createCallback(SimulationEventService.PIPE));
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop() {
        String result = simulator.stop();
        return Map.of("success", true, "message", result);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("running", simulator.isRunning());
        status.put("writerProcess", processToMap(simulator.getWriterProcess()));
        status.put("readerProcess", processToMap(simulator.getReaderProcess()));
        status.put("bufferSize", simulator.getPipeBuffer().size());
        status.put("capacity", simulator.getCapacity());
        status.put("bufferContents", new ArrayList<>(simulator.getPipeBuffer()));
        return status;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventService.createEmitter(SimulationEventService.PIPE);
    }

    @GetMapping("/logs")
    public Map<String, Object> logs() {
        List<String> events = eventService.getEvents(SimulationEventService.PIPE);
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