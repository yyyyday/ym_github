package com.example.demo.ipc.simulation;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.ProcessModel.ProcessState;

import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 管道(Pipe)通信模拟器
 * 模拟Unix管道机制：一个进程写数据，另一个进程读数据
 */
public class PipeSimulator {

    private final Queue<String> pipeBuffer;
    private final int capacity;
    private ProcessModel writerProcess;
    private ProcessModel readerProcess;
    private boolean running;
    private final AtomicInteger threadCompletion = new AtomicInteger(0);
    private Thread writerThread;
    private Thread readerThread;

    public PipeSimulator() {
        this.pipeBuffer = new LinkedList<>();
        this.capacity = 5; // 管道缓冲区容量
        this.running = false;
    }

    /**
     * 初始化管道
     */
    public void init() {
        ProcessModel.resetCounter();
        writerProcess = new ProcessModel("写入进程");
        readerProcess = new ProcessModel("读取进程");
        pipeBuffer.clear();
    }

    public ProcessModel getWriterProcess() {
        return writerProcess;
    }

    public ProcessModel getReaderProcess() {
        return readerProcess;
    }

    public Queue<String> getPipeBuffer() {
        return pipeBuffer;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * 启动管道通信模拟
     */
    public synchronized String start(String[] writeData, Consumer<String> logCallback) {
        if (running) {
            return "管道通信已在运行中";
        }
        if (writeData == null || writeData.length == 0) {
            return "错误：没有要写入的数据";
        }

        running = true;
        threadCompletion.set(0);
        pipeBuffer.clear();

        writerThread = new Thread(() -> {
            try {
                writerProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【写入进程】开始向管道写入数据...");

                for (int i = 0; i < writeData.length; i++) {
                    if (!running) break;
                    synchronized (PipeSimulator.this) {
                        while (pipeBuffer.size() >= capacity && running) {
                            writerProcess.setState(ProcessState.BLOCKED);
                            logCallback.accept("【写入进程】管道已满，等待读取...");
                            PipeSimulator.this.wait(500);
                        }
                        if (!running) break;
                        writerProcess.setState(ProcessState.RUNNING);
                        String data = writeData[i];
                        pipeBuffer.add(data);
                        writerProcess.setCurrentAction("写入: " + data);
                        logCallback.accept("【写入进程】写入数据: \"" + data + "\" (缓冲区: "
                                + pipeBuffer.size() + "/" + capacity + ")");
                        PipeSimulator.this.notifyAll();
                    }
                    Thread.sleep(800); // 模拟写入延迟
                }

                writerProcess.setCurrentAction("写入完成");
                logCallback.accept("【写入进程】所有数据写入完成");
            } catch (InterruptedException e) {
                logCallback.accept("【写入进程】被中断");
            } finally {
                writerProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "PipeWriter");

        readerThread = new Thread(() -> {
            try {
                readerProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【读取进程】准备从管道读取数据...");

                int expectedCount = writeData.length;
                int readCount = 0;
                while (running && readCount < expectedCount) {
                    synchronized (PipeSimulator.this) {
                        while (pipeBuffer.isEmpty() && running) {
                            readerProcess.setState(ProcessState.BLOCKED);
                            logCallback.accept("【读取进程】管道为空，等待写入...");
                            PipeSimulator.this.wait(500);
                        }
                        if (!running || pipeBuffer.isEmpty()) break;
                        readerProcess.setState(ProcessState.RUNNING);
                        String data = pipeBuffer.poll();
                        readCount++;
                        readerProcess.setCurrentAction("读取: " + data);
                        logCallback.accept("【读取进程】读取数据: \"" + data + "\" (还剩 "
                                + pipeBuffer.size() + " 个数据)");
                        PipeSimulator.this.notifyAll();
                    }
                    Thread.sleep(600); // 模拟读取延迟
                }

                readerProcess.setCurrentAction("读取完成");
                logCallback.accept("【读取进程】所有数据读取完成，共读取 " + readCount + " 条");
            } catch (InterruptedException e) {
                logCallback.accept("【读取进程】被中断");
            } finally {
                readerProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "PipeReader");

        writerThread.start();
        readerThread.start();
        return "管道通信已启动";
    }

    /**
     * 停止管道通信模拟
     */
    public synchronized String stop() {
        if (!running) {
            return "管道通信未在运行";
        }
        running = false;
        notifyAll();
        if (writerThread != null) {
            writerThread.interrupt();
        }
        if (readerThread != null) {
            readerThread.interrupt();
        }
        return "管道通信已停止";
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