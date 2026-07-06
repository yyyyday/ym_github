package com.example.demo.ipc.simulation;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.ProcessModel.ProcessState;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 信号量(Semaphore)模拟器
 * 模拟信号量机制：P/V操作实现进程同步与互斥
 */
public class SemaphoreSimulator {

    private Semaphore semaphore;
    private final List<ProcessModel> processes;
    private int sharedResource;
    private boolean running;
    private final List<Thread> processThreads;
    private final AtomicInteger threadCompletion;
    private String simulationMode;

    public SemaphoreSimulator() {
        this.processes = new ArrayList<>();
        this.processThreads = new ArrayList<>();
        this.threadCompletion = new AtomicInteger(0);
        this.sharedResource = 0;
        this.simulationMode = "互斥访问";
    }

    /**
     * 初始化信号量
     */
    public void init() {
        ProcessModel.resetCounter();
        processes.clear();
        processThreads.clear();
        sharedResource = 0;
        // 初始化信号量，初始值为1（互斥信号量）
        semaphore = new Semaphore(1, true);
        running = false;
    }

    public List<ProcessModel> getProcesses() {
        return processes;
    }

    public Semaphore getSemaphore() {
        return semaphore;
    }

    public int getSharedResource() {
        return sharedResource;
    }

    public boolean isRunning() {
        return running;
    }

    public String getSimulationMode() {
        return simulationMode;
    }

    /**
     * 设置信号量初始值
     */
    public void setInitialPermits(int permits) {
        semaphore = new Semaphore(permits, true);
    }

    /**
     * 启动信号量模拟
     */
    public synchronized String start(int processCount, Consumer<String> logCallback) {
        if (running) {
            return "信号量模拟已在运行中";
        }
        if (processCount < 2 || processCount > 5) {
            return "错误：进程数必须在2-5之间";
        }

        running = true;
        threadCompletion.set(0);
        processes.clear();
        processThreads.clear();
        sharedResource = 0;

        // 创建进程
        for (int i = 0; i < processCount; i++) {
            ProcessModel proc = new ProcessModel("进程" + (char) ('A' + i));
            processes.add(proc);
        }

        logCallback.accept("信号量初始化完成，当前许可数: " + semaphore.availablePermits());
        logCallback.accept("共 " + processCount + " 个进程将竞争访问共享资源");
        logCallback.accept("========== 开始模拟 ==========");

        // 为每个进程创建工作线程
        for (int i = 0; i < processCount; i++) {
            ProcessModel proc = processes.get(i);
            Thread t = new Thread(() -> {
                try {
                    proc.setState(ProcessState.READY);
                    logCallback.accept(proc.getName() + " 就绪，等待信号量...");

                    // P操作 - 申请资源
                    semaphore.acquire();
                    proc.setState(ProcessState.RUNNING);
                    logCallback.accept(proc.getName() + " [P操作] 获得信号量，进入临界区");

                    // 访问临界资源
                    for (int j = 0; j < 3; j++) {
                        if (!running) break;
                        int oldValue = sharedResource;
                        sharedResource++;
                        proc.setCurrentAction("访问临界区: " + oldValue + " → " + sharedResource);
                        logCallback.accept(proc.getName() + " 访问共享资源: " + oldValue + " → " + sharedResource);
                        Thread.sleep(500 + (int)(Math.random() * 500));
                    }

                    // V操作 - 释放资源
                    proc.setCurrentAction("释放信号量");
                    logCallback.accept(proc.getName() + " [V操作] 释放信号量，离开临界区");
                    semaphore.release();

                    proc.setCurrentAction("执行完毕");
                    logCallback.accept(proc.getName() + " 运行结束");
                } catch (InterruptedException e) {
                    logCallback.accept(proc.getName() + " 被中断");
                } finally {
                    proc.setState(ProcessState.TERMINATED);
                    checkCompletion(processCount);
                }
            }, "SemProc-" + proc.getName());
            processThreads.add(t);
            t.start();
        }

        // 监控线程 - 报告信号量状态
        Thread monitorThread = new Thread(() -> {
            try {
                while (running) {
                    Thread.sleep(300);
                    int available = semaphore.availablePermits();
                    int queueLength = semaphore.getQueueLength();
                    if (queueLength > 0) {
                        logCallback.accept("[信号量状态] 可用许可: " + available
                                + ", 等待进程数: " + queueLength);
                    }
                }
            } catch (InterruptedException e) {
                // 监控线程被中断
            }
        }, "SemMonitor");
        monitorThread.start();

        return "信号量模拟已启动，" + processCount + " 个进程并发执行";
    }

    /**
     * 停止信号量模拟
     */
    public synchronized String stop() {
        if (!running) {
            return "信号量模拟未在运行";
        }
        running = false;
        for (Thread t : processThreads) {
            if (t != null) t.interrupt();
        }
        return "信号量模拟已停止";
    }

    /**
     * 检查所有线程是否已完成，完成后重置running标志
     */
    private void checkCompletion(int totalThreads) {
        if (threadCompletion.incrementAndGet() >= totalThreads) {
            running = false;
        }
    }
}