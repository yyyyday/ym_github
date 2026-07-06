package com.example.demo.ipc.controller;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.service.SimulationEventService;
import com.example.demo.ipc.simulation.SemaphoreSimulator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/**
 * 信号量(Semaphore)同步 REST Controller
 */
@RestController
@RequestMapping(value = "/api/semaphore", produces = "application/json;charset=UTF-8")
public class SemaphoreController {

    @Autowired
    private SimulationEventService eventService;

    private final SemaphoreSimulator simulator = new SemaphoreSimulator();

    public SemaphoreController() {
        simulator.init();
    }

    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody Map<String, Integer> body) {
        int processCount = body.getOrDefault("processCount", 3);
        int permits = body.getOrDefault("permits", 1);

        simulator.init();
        simulator.setInitialPermits(permits);

        eventService.clearEvents(SimulationEventService.SEMAPHORE);
        String result = simulator.start(processCount,
                eventService.createCallback(SimulationEventService.SEMAPHORE));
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
        status.put("availablePermits", simulator.getSemaphore().availablePermits());
        status.put("queueLength", simulator.getSemaphore().getQueueLength());
        status.put("sharedResource", simulator.getSharedResource());
        status.put("simulationMode", simulator.getSimulationMode());

        List<Map<String, Object>> processes = new ArrayList<>();
        for (ProcessModel p : simulator.getProcesses()) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.getId());
            pm.put("name", p.getName());
            pm.put("state", p.getState().getDisplayName());
            pm.put("action", p.getCurrentAction());
            processes.add(pm);
        }
        status.put("processes", processes);
        return status;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventService.createEmitter(SimulationEventService.SEMAPHORE);
    }

    @GetMapping("/logs")
    public Map<String, Object> logs() {
        List<String> events = eventService.getEvents(SimulationEventService.SEMAPHORE);
        return Map.of("events", events, "count", events.size());
    }
}