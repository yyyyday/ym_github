package com.example.demo.ipc.simulation;

import com.example.demo.ipc.model.ProcessModel;
import com.example.demo.ipc.model.ProcessModel.ProcessState;

import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 套接字(Socket)通信模拟器
 * 模拟TCP Socket通信：客户端-服务器模式
 */
public class SocketSimulator {

    private ProcessModel serverProcess;
    private ProcessModel clientProcess;
    private boolean running;
    private final AtomicInteger threadCompletion = new AtomicInteger(0);
    private Thread serverThread;
    private Thread clientThread;
    private int port;

    private PipedOutputStream serverOutputStream;
    private PipedInputStream serverInputStream;
    private PipedOutputStream clientOutputStream;
    private PipedInputStream clientInputStream;

    public SocketSimulator() {
        this.port = 8080;
        this.running = false;
    }

    /**
     * 初始化Socket模拟
     */
    public void init() {
        ProcessModel.resetCounter();
        serverProcess = new ProcessModel("服务器进程");
        clientProcess = new ProcessModel("客户端进程");
        try {
            serverOutputStream = new PipedOutputStream();
            serverInputStream = new PipedInputStream();
            clientOutputStream = new PipedOutputStream();
            clientInputStream = new PipedInputStream();

            serverOutputStream.connect(clientInputStream);
            clientOutputStream.connect(serverInputStream);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public ProcessModel getServerProcess() {
        return serverProcess;
    }

    public ProcessModel getClientProcess() {
        return clientProcess;
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        return port;
    }

    /**
     * 启动Socket通信模拟
     */
    public synchronized String start(Consumer<String> logCallback) {
        if (running) {
            return "Socket通信已在运行中";
        }

        running = true;
        threadCompletion.set(0);
        init();

        serverThread = new Thread(() -> {
            BufferedReader reader = null;
            PrintWriter writer = null;
            try {
                serverProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【服务器】启动，监听端口: " + port);

                Thread.sleep(500);
                logCallback.accept("【服务器】等待客户端连接...");

                Thread.sleep(800);
                logCallback.accept("【服务器】客户端已连接 (三次握手完成)");

                reader = new BufferedReader(new InputStreamReader(serverInputStream));
                writer = new PrintWriter(new OutputStreamWriter(serverOutputStream), true);

                String request;
                int requestCount = 0;
                while (running && requestCount < 5) {
                    request = reader.readLine();
                    if (request == null) {
                        logCallback.accept("【服务器】客户端断开连接");
                        break;
                    }
                    if (request.isEmpty()) continue;

                    requestCount++;
                    serverProcess.setCurrentAction("处理请求: " + request);
                    logCallback.accept("【服务器】收到客户端消息: \"" + request + "\"");

                    String response = handleRequest(request);
                    Thread.sleep(500);
                    writer.println(response);
                    serverProcess.setCurrentAction("发送响应: " + response);
                    logCallback.accept("【服务器】发送响应: \"" + response + "\"");
                }

                serverProcess.setCurrentAction("连接关闭");
                logCallback.accept("【服务器】客户端断开连接");
            } catch (IOException e) {
                if (running) {
                    logCallback.accept("【服务器】连接异常: " + e.getMessage());
                }
            } catch (InterruptedException e) {
                logCallback.accept("【服务器】被中断");
            } finally {
                closeQuietly(reader);
                closeQuietly(writer);
                serverProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "SocketServer");

        clientThread = new Thread(() -> {
            PrintWriter writer = null;
            BufferedReader reader = null;
            try {
                clientProcess.setState(ProcessState.RUNNING);
                logCallback.accept("【客户端】启动，连接服务器 127.0.0.1:" + port);

                Thread.sleep(300);
                logCallback.accept("【客户端】发送连接请求 (SYN)");
                Thread.sleep(400);
                logCallback.accept("【客户端】收到服务器确认 (SYN-ACK)");
                Thread.sleep(300);
                logCallback.accept("【客户端】发送确认 (ACK) - 连接建立");

                writer = new PrintWriter(new OutputStreamWriter(clientOutputStream), true);
                reader = new BufferedReader(new InputStreamReader(clientInputStream));

                String[] requests = {"GET /index.html", "POST /api/data", "GET /status"};
                for (int i = 0; i < requests.length; i++) {
                    if (!running) break;
                    String req = requests[i];
                    clientProcess.setCurrentAction("发送: " + req);
                    logCallback.accept("【客户端】发送: \"" + req + "\"");

                    writer.println(req);

                    String response = reader.readLine();
                    if (response != null) {
                        clientProcess.setCurrentAction("收到: " + response);
                        logCallback.accept("【客户端】收到响应: \"" + response + "\"");
                    } else {
                        logCallback.accept("【客户端】未收到响应");
                    }
                    Thread.sleep(1000);
                }

                clientProcess.setCurrentAction("通信完毕");
                logCallback.accept("【客户端】通信完成，关闭连接 (四次挥手)");
            } catch (IOException e) {
                if (running) {
                    logCallback.accept("【客户端】连接异常: " + e.getMessage());
                }
            } catch (InterruptedException e) {
                logCallback.accept("【客户端】被中断");
            } finally {
                closeQuietly(writer);
                closeQuietly(reader);
                clientProcess.setState(ProcessState.TERMINATED);
                checkCompletion(2);
            }
        }, "SocketClient");

        serverThread.start();
        clientThread.start();
        return "Socket通信模拟已启动";
    }

    /**
     * 手动发送客户端消息
     */
    public synchronized String manualSend(String message) {
        if (!running) {
            return "错误：Socket通信未运行";
        }
        if (message == null || message.trim().isEmpty()) {
            return "错误：消息内容不能为空";
        }
        try {
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(clientOutputStream), true);
            writer.println(message.trim());
            return "客户端已发送: \"" + message + "\"";
        } catch (Exception e) {
            return "错误：发送失败 - " + e.getMessage();
        }
    }

    /**
     * 处理客户端请求
     */
    private String handleRequest(String request) {
        if (request.startsWith("GET /")) {
            String resource = request.substring(5);
            if (resource.startsWith("index")) {
                return "HTTP/1.1 200 OK (HTML content)";
            } else if (resource.startsWith("status")) {
                return "HTTP/1.1 200 OK (Server is running)";
            }
            return "HTTP/1.1 404 Not Found";
        } else if (request.startsWith("POST /")) {
            return "HTTP/1.1 201 Created (Data accepted)";
        }
        return "HTTP/1.1 400 Bad Request";
    }

    /**
     * 停止Socket通信模拟
     */
    public synchronized String stop() {
        if (!running) {
            return "Socket通信未在运行";
        }
        running = false;
        if (serverThread != null) serverThread.interrupt();
        if (clientThread != null) clientThread.interrupt();
        try {
            if (serverOutputStream != null) serverOutputStream.close();
            if (serverInputStream != null) serverInputStream.close();
            if (clientOutputStream != null) clientOutputStream.close();
            if (clientInputStream != null) clientInputStream.close();
        } catch (IOException e) {
            // ignore
        }
        return "Socket通信已停止";
    }

    private void checkCompletion(int totalThreads) {
        if (threadCompletion.incrementAndGet() >= totalThreads) {
            running = false;
        }
    }

    private void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }
}
