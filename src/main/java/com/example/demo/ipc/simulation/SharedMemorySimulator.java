package com.example.demo.ipc.simulation;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.ProcessModel.ProcessState;
import com.example.demo.ipc.model.SharedMemoryBlock;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 共享内存(Shared Memory)模拟器
 * 模拟System V共享内存机制：多进程共享同一块内存区域
 */
public class SharedMemorySimulator {

    private SharedMemoryBlock sharedMemory;
    private final List<ProcessModel> processes;
    private final List<Thread> processThreads;
    private boolean running;
    private final AtomicInteger threadCompletion = new AtomicInteger(0);
    private String lastWriteContent;

    public SharedMemorySimulator() {
        this.processes = new ArrayList<>();
        this.processThreads = new ArrayList<>();
        this.running = false;
        this.lastWriteContent = "";
    }

    /**
     * 初始化共享内存
     */
    public void init() {
        ProcessModel.resetCounter();
        processes.clear();
        processThreads.clear();
        sharedMemory = new SharedMemoryBlock(1, "共享内存区", 64);
        lastWriteContent = "";
    }

    public SharedMemoryBlock getSharedMemory() {
        return sharedMemory;
    }

    public List<ProcessModel> getProcesses() {
        return processes;
    }

    public ProcessModel getProcessA() {
        return processes.isEmpty() ? null : processes.get(0);
    }

    public ProcessModel getProcessB() {
        return processes.size() < 2 ? null : processes.get(1);
    }

    public boolean isRunning() {
        return running;
    }

    public String getLastWriteContent() {
        return lastWriteContent;
    }

    /**
     * 启动共享内存模拟
     */
    public synchronized String start(int processCount, Consumer<String> logCallback) {
        if (running) {
            return "共享内存模拟已在运行中";
        }
        if (processCount < 2 || processCount > 5) {
            return "错误：进程数必须在2-5之间";
        }

        running = true;
        threadCompletion.set(0);
        processes.clear();
        processThreads.clear();
        sharedMemory = new SharedMemoryBlock(1, "共享内存区", 64);
        lastWriteContent = "";

        for (int i = 0; i < processCount; i++) {
            ProcessModel proc = new ProcessModel("进程" + (char) ('A' + i));
            processes.add(proc);
        }

        logCallback.accept("共享内存初始化完成，内存大小: " + sharedMemory.getSize() + "字节");
        logCallback.accept("共 " + processCount + " 个进程将访问共享内存");
        logCallback.accept("========== 开始模拟 ==========");

        for (int i = 0; i < processCount; i++) {
            final ProcessModel proc = processes.get(i);
            final int procIndex = i;

            Thread t = new Thread(() -> {
                try {
                    proc.setState(ProcessState.RUNNING);
                    logCallback.accept("【" + proc.getName() + "】启动，准备访问共享内存...");

                    if (procIndex % 2 == 0) {
                        writeProcessLogic(proc, procIndex, logCallback);
                    } else {
                        readProcessLogic(proc, procIndex, logCallback);
                    }
                } catch (InterruptedException e) {
                    logCallback.accept("【" + proc.getName() + "】被中断");
                } finally {
                    proc.setState(ProcessState.TERMINATED);
                    checkCompletion(processCount);
                }
            }, "ShmProcess-" + proc.getName());

            processThreads.add(t);
            t.start();
        }

        return "共享内存模拟已启动，" + processCount + " 个进程并发访问";
    }

    /**
     * 写入进程逻辑
     */
    private void writeProcessLogic(ProcessModel proc, int procIndex, Consumer<String> logCallback) throws InterruptedException {
        String[] writeData = {"Hello", "Shared", "Memory", "IPC"};
        int startOffset = procIndex * 8;

        for (int j = 0; j < writeData.length; j++) {
            if (!running) break;
            byte[] data = writeData[j].getBytes(StandardCharsets.UTF_8);
            int offset = startOffset + j * 10;
            if (offset + data.length > sharedMemory.getSize()) break;

            boolean success = sharedMemory.write(offset, data, proc.getId(), proc.getName());
            if (success) {
                lastWriteContent = writeData[j];
                proc.setCurrentAction("写入: " + writeData[j]);
                logCallback.accept("【" + proc.getName() + "】写入数据 \"" + writeData[j]
                        + "\" 到偏移量 " + offset);
                logCallback.accept("【共享内存】当前内容: \""
                        + sharedMemory.getContentAsString() + "\"");
            }
            Thread.sleep(1000);
        }

        proc.setCurrentAction("写入完毕");
        logCallback.accept("【" + proc.getName() + "】所有数据写入完成");
    }

    /**
     * 读取进程逻辑
     */
    private void readProcessLogic(ProcessModel proc, int procIndex, Consumer<String> logCallback) throws InterruptedException {
        Thread.sleep(600);

        int startOffset = (procIndex - 1) * 8;
        for (int j = 0; j < 4; j++) {
            if (!running) break;
            int offset = startOffset + j * 10;
            if (offset >= sharedMemory.getSize()) break;

            byte[] readData = sharedMemory.read(offset, 10);
            String content = new String(readData, StandardCharsets.UTF_8).trim();
            if (!content.isEmpty()) {
                proc.setCurrentAction("读取偏移量" + offset + ": " + content);
                logCallback.accept("【" + proc.getName() + "】从偏移量 " + offset + " 读取: \"" + content + "\"");
            } else {
                logCallback.accept("【" + proc.getName() + "】从偏移量 " + offset + " 读取: (空白)");
            }
            Thread.sleep(800);
        }

        proc.setCurrentAction("读取完毕");
        logCallback.accept("【" + proc.getName() + "】共享内存最终内容: \""
                + sharedMemory.getContentAsString() + "\"");
        logCallback.accept("【" + proc.getName() + "】读取完成");
    }

    /**
     * 手动写入共享内存
     */
    public synchronized String manualWrite(String content, int writerIndex) {
        if (sharedMemory == null) {
            return "错误：请先启动共享内存模拟";
        }
        if (content == null || content.trim().isEmpty()) {
            return "错误：写入内容不能为空";
        }

        byte[] data = content.getBytes(StandardCharsets.UTF_8);
        if (data.length > sharedMemory.getSize()) {
            return "错误：内容过长，最大支持 " + sharedMemory.getSize() + " 字节";
        }

        sharedMemory.clear();

        ProcessModel writer = null;
        if (writerIndex >= 0 && writerIndex < processes.size()) {
            writer = processes.get(writerIndex);
        }

        boolean success = sharedMemory.write(0, data,
                writer != null ? writer.getId() : 0,
                writer != null ? writer.getName() : "手动操作");

        if (success) {
            lastWriteContent = content;
            if (!running && writer != null) {
                writer.setState(ProcessState.RUNNING);
                writer.setCurrentAction("手动写入: " + content);
                for (int i = 0; i < processes.size(); i++) {
                    if (i != writerIndex) {
                        processes.get(i).setState(ProcessState.RUNNING);
                        processes.get(i).setCurrentAction("等待读取...");
                    }
                }
            }
            String writerName = writer != null ? writer.getName() : "手动操作";
            return "【" + writerName + "】写入成功，共享内存内容: \"" + sharedMemory.getContentAsString() + "\"";
        }
        return "错误：写入失败";
    }

    /**
     * 手动读取共享内存
     */
    public synchronized String manualRead(int readerIndex) {
        if (sharedMemory == null) {
            return "错误：请先启动共享内存模拟";
        }

        String content = sharedMemory.getContentAsString();
        ProcessModel reader = null;
        if (readerIndex >= 0 && readerIndex < processes.size()) {
            reader = processes.get(readerIndex);
        }

        if (!running && reader != null) {
            reader.setState(ProcessState.RUNNING);
            reader.setCurrentAction("手动读取: " + content);
        }

        String readerName = reader != null ? reader.getName() : "手动操作";
        return "【" + readerName + "】读取共享内存内容: \"" + content + "\" (大小:" + sharedMemory.getSize() + "字节)";
    }

    /**
     * 停止共享内存模拟
     */
    public synchronized String stop() {
        if (!running) {
            return "共享内存模拟未在运行";
        }
        running = false;
        for (Thread t : processThreads) {
            if (t != null) t.interrupt();
        }
        return "共享内存模拟已停止";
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
