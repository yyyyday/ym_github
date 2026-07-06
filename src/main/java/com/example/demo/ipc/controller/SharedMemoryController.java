package com.example.demo.ipc.controller;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.SharedMemoryBlock;
import com.example.demo.ipc.service.SimulationEventService;
import com.example.demo.ipc.simulation.SharedMemorySimulator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 共享内存(Shared Memory)通信 REST Controller
 */
@RestController
@RequestMapping(value = "/api/shared-memory", produces = "application/json;charset=UTF-8")
public class SharedMemoryController {

    @Autowired
    private SimulationEventService eventService;

    private final SharedMemorySimulator simulator = new SharedMemorySimulator();

    public SharedMemoryController() {
        simulator.init();
    }

    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody(required = false) Map<String, Object> body) {
        int processCount = body != null ? ((Number) body.getOrDefault("processCount", 2)).intValue() : 2;
        if (processCount < 2 || processCount > 5) {
            return Map.of("success", false, "message", "错误：进程数必须在2-5之间");
        }
        eventService.clearEvents(SimulationEventService.SHARED_MEMORY);
        String result = simulator.start(processCount, eventService.createCallback(SimulationEventService.SHARED_MEMORY));
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop() {
        String result = simulator.stop();
        return Map.of("success", true, "message", result);
    }

    @PostMapping("/write")
    public Map<String, Object> write(@RequestBody Map<String, Object> body) {
        String content = body.getOrDefault("content", "").toString();
        int writerIndex = body.containsKey("writerIndex") ? ((Number) body.get("writerIndex")).intValue() : 0;
        String result = simulator.manualWrite(content, writerIndex);
        return Map.of("success", !result.startsWith("错误"), "message", result);
    }

    @PostMapping("/read")
    public Map<String, Object> read(@RequestBody(required = false) Map<String, Object> body) {
        int readerIndex = body != null && body.containsKey("readerIndex") ? ((Number) body.get("readerIndex")).intValue() : 1;
        String result = simulator.manualRead(readerIndex);
        return Map.of("success", true, "message", result);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("running", simulator.isRunning());
        
        List<Map<String, Object>> processList = simulator.getProcesses().stream()
                .map(this::processToMap)
                .toList();
        status.put("processes", processList);
        status.put("processCount", processList.size());
        
        if (!processList.isEmpty()) {
            status.put("processA", processList.get(0));
            if (processList.size() >= 2) {
                status.put("processB", processList.get(1));
            }
        }
        
        SharedMemoryBlock shm = simulator.getSharedMemory();
        status.put("memorySize", shm.getSize());
        status.put("memoryContent", shm.getContentAsString());
        status.put("lastWriter", shm.getWriterName());
        status.put("lastUpdated", shm.getLastUpdated());
        status.put("lastWriteContent", simulator.getLastWriteContent());
        return status;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventService.createEmitter(SimulationEventService.SHARED_MEMORY);
    }

    @GetMapping("/logs")
    public Map<String, Object> logs() {
        List<String> events = eventService.getEvents(SimulationEventService.SHARED_MEMORY);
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
