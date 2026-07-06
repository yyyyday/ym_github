package com.example.demo.ipc.simulation;

import com.example.demo.ipc.model.Message;
import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.ProcessModel.ProcessState;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 消息队列(Message Queue)模拟器
 * 模拟POSIX消息队列机制：多进程通过消息队列通信
 */
public class MessageQueueSimulator {

    private final PriorityQueue<Message> messageQueue;
    private final int maxMessages;
    private ProcessModel senderProcess;
    private ProcessModel receiverProcess;
    private boolean running;
    private final AtomicInteger threadCompletion = new AtomicInteger(0);
    private Thread senderThread;
    private Thread receiverThread;
    private final List<String> availableMessages;

    public MessageQueueSimulator() {
        this.maxMessages = 10;
        this.messageQueue = new PriorityQueue<>(
                (m1, m2) -> Integer.compare(m2.getPriority(), m1.getPriority()) // 优先级高的先出
        );
        this.availableMessages = new ArrayList<>();
        this.running = false;
    }

    /**
     * 初始化消息队列
     */
    public void init() {
        ProcessModel.resetCounter();
        senderProcess = new ProcessModel("发送进程");
        receiverProcess = new ProcessModel("接收进程");
        messageQueue.clear();
        availableMessages.clear();

        availableMessages.add("Hello, World!");
        availableMessages.add("Process Communication Test");
        availableMessages.add("Message Queue Simulation");
        availableMessages.add("High Priority Message");
        availableMessages.add("Normal Data Packet");
        availableMessages.add("System Status Report");
        availableMessages.add("User Request Data");
    }

    public ProcessModel getSenderProcess() {
        return senderProcess;
    }

    public ProcessModel getReceiverProcess() {
        return receiverProcess;
    }

    public PriorityQueue<Message> getMessageQueue() {
        return messageQueue;
    }

    public boolean isRunning() {
        return running;
    }

    public List<String> getAvailableMessages() {
        return availableMessages;
    }

    /**
     * 发送一条消息
     */
    public synchronized void sendMessage(String content, int priority, Consumer<String> logCallback) {
        Message msg = new Message(content, senderProcess.getId(), senderProcess.getName(), priority);
        messageQueue.offer(msg);
        logCallback.accept("【发送进程】发送消息: " + msg);
        notifyAll();
    }

    /**
     * 启动消息队列模拟
     */
    public synchronized String start(Consumer<String> logCallback) {
        if (running) {
            return "消息队列已在运行中";
        }

        running = true;
        threadCompletion.set(0);
        messageQueue.clear();

        senderThread = new Thread(() -> {
            try {
                senderProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【发送进程】开始发送消息...");

                // 自动发送预设消息
                String[] messages = {
                        "Hello, World!",
                        "Process Communication Test",
                        "High Priority Message"
                };
                int[] priorities = {1, 2, 5};

                for (int i = 0; i < messages.length; i++) {
                    if (!running) break;
                    synchronized (MessageQueueSimulator.this) {
                        while (messageQueue.size() >= maxMessages && running) {
                            senderProcess.setState(ProcessState.BLOCKED);
                            logCallback.accept("【发送进程】消息队列已满，等待...");
                            MessageQueueSimulator.this.wait(500);
                        }
                        if (!running) break;
                        sendMessage(messages[i], priorities[i], logCallback);
                        senderProcess.setCurrentAction("发送: " + messages[i]);
                    }
                    Thread.sleep(1000);
                }

                senderProcess.setCurrentAction("消息发送完毕");
                logCallback.accept("【发送进程】所有消息发送完成");
            } catch (InterruptedException e) {
                logCallback.accept("【发送进程】被中断");
            } finally {
                senderProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "MsgQueueSender");

        receiverThread = new Thread(() -> {
            try {
                receiverProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【接收进程】准备接收消息...");

                int expectedMessages = 3;
                int received = 0;
                while (running && received < expectedMessages) {
                    synchronized (MessageQueueSimulator.this) {
                        while (messageQueue.isEmpty() && running) {
                            receiverProcess.setState(ProcessState.BLOCKED);
                            logCallback.accept("【接收进程】消息队列为空，等待消息...");
                            MessageQueueSimulator.this.wait(500);
                        }
                        if (!running || messageQueue.isEmpty()) break;
                        receiverProcess.setState(ProcessState.RUNNING);
                        Message msg = messageQueue.poll();
                        received++;
                        receiverProcess.setCurrentAction("接收: " + msg.getContent());
                        logCallback.accept("【接收进程】接收消息: " + msg);
                        MessageQueueSimulator.this.notifyAll();
                    }
                    Thread.sleep(1500);
                }

                receiverProcess.setCurrentAction("消息接收完毕");
                logCallback.accept("【接收进程】消息接收完成，共接收 " + received + " 条消息");
            } catch (InterruptedException e) {
                logCallback.accept("【接收进程】被中断");
            } finally {
                receiverProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "MsgQueueReceiver");

        senderThread.start();
        receiverThread.start();
        return "消息队列通信已启动";
    }

    /**
     * 停止消息队列模拟
     */
    public synchronized String stop() {
        if (!running) {
            return "消息队列未在运行";
        }
        running = false;
        notifyAll();
        if (senderThread != null) senderThread.interrupt();
        if (receiverThread != null) receiverThread.interrupt();
        return "消息队列通信已停止";
    }

    /**
     * 检查所有线程是否已完成，完成后重置running标志
     */
    private void checkCompletion(int totalThreads) {
        if (threadCompletion.incrementAndGet() >= totalThreads) {
            running = false;
        }
    }

    /**
     * 手动发送一条消息到队列
     */
    public synchronized String manualSend(String content, int priority) {
        if (senderProcess == null) {
            return "错误：请先启动消息队列模拟";
        }
        if (content == null || content.trim().isEmpty()) {
            return "错误：消息内容不能为空";
        }
        if (priority < 0 || priority > 10) {
            return "错误：优先级必须在0-10之间";
        }
        if (messageQueue.size() >= maxMessages) {
            return "错误：消息队列已满(最大" + maxMessages + "条)";
        }
        Message msg = new Message(content.trim(), senderProcess.getId(), senderProcess.getName(), priority);
        messageQueue.offer(msg);
        // 如果模拟已结束但进程状态为终止，重新激活发送进程状态用于显示
        if (!running) {
            senderProcess.setState(ProcessState.RUNNING);
            senderProcess.setCurrentAction("手动发送: " + content.trim());
            receiverProcess.setState(ProcessState.RUNNING);
            receiverProcess.setCurrentAction("等待接收...");
        }
        notifyAll();
        return "消息已发送: " + msg;
    }

    /**
     * 手动接收一条消息
     */
    public synchronized String manualReceive() {
        if (senderProcess == null) {
            return "错误：请先启动消息队列模拟";
        }
        if (messageQueue.isEmpty()) {
            return "提示：消息队列为空，没有可接收的消息";
        }
        Message msg = messageQueue.poll();
        // 如果模拟已结束，更新进程状态用于显示
        if (!running) {
            receiverProcess.setState(ProcessState.RUNNING);
            receiverProcess.setCurrentAction("手动接收: " + msg.getContent());
        }
        notifyAll();
        return "收到消息: " + msg;
    }

    public int getMessageCount() {
        return messageQueue.size();
    }

    public int getMaxMessages() {
        return maxMessages;
    }
}