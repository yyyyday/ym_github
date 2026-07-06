package com.example.demo.ipc.model;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 共享内存块模型 - 表示一块共享内存区域
 */
public class SharedMemoryBlock {
    private final int blockId;
    private final String name;
    private final int size;
    private final byte[] data;
    private int writerId = -1;
    private String writerName = "无";
    private String lastUpdated = "从未写入";

    public SharedMemoryBlock(int blockId, String name, int size) {
        this.blockId = blockId;
        this.name = name;
        this.size = size;
        this.data = new byte[size];
    }

    public int getBlockId() {
        return blockId;
    }

    public String getName() {
        return name;
    }

    public int getSize() {
        return size;
    }

    public int getWriterId() {
        return writerId;
    }

    public String getWriterName() {
        return writerName;
    }

    public String getLastUpdated() {
        return lastUpdated;
    }

    /**
     * 写入数据到共享内存
     */
    public synchronized boolean write(int offset, byte[] srcData, int processId, String processName) {
        if (offset < 0 || offset >= size) {
            return false;
        }
        int len = Math.min(srcData.length, size - offset);
        System.arraycopy(srcData, 0, data, offset, len);
        this.writerId = processId;
        this.writerName = processName;
        this.lastUpdated = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        return true;
    }

    /**
     * 从共享内存读取数据
     */
    public synchronized byte[] read(int offset, int length) {
        if (offset < 0 || offset >= size) {
            return new byte[0];
        }
        int len = Math.min(length, size - offset);
        byte[] result = new byte[len];
        System.arraycopy(data, offset, result, 0, len);
        return result;
    }

    /**
     * 获取共享内存内容的字符串表示（UTF-8编码）
     */
    public synchronized String getContentAsString() {
        int len = data.length;
        while (len > 0 && data[len - 1] == 0) {
            len--;
        }
        if (len == 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < data.length; i++) {
                sb.append('.');
            }
            return sb.toString();
        }
        return new String(data, 0, len, StandardCharsets.UTF_8);
    }

    /**
     * 清空共享内存
     */
    public synchronized void clear() {
        for (int i = 0; i < data.length; i++) {
            data[i] = 0;
        }
        this.writerId = -1;
        this.writerName = "无";
        this.lastUpdated = "从未写入";
    }

    /**
     * 获取共享内存原始字节数据
     */
    public synchronized byte[] getData() {
        return data.clone();
    }

    @Override
    public String toString() {
        return String.format("共享内存[%s] ID:%d 大小:%d字节 最后写入:%s",
                name, blockId, size, writerName);
    }
}
