package com.example.demo.ipc.model;

/**
 * 模拟进程模型 - 表示一个模拟的进程
 */
public class ProcessModel {
    private static int nextId = 1;

    private final int id;
    private final String name;
    private ProcessState state;
    private String currentAction;

    public enum ProcessState {
        READY("就绪"),
        RUNNING("运行"),
        BLOCKED("阻塞"),
        TERMINATED("终止");

        private final String displayName;

        ProcessState(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public ProcessModel(String name) {
        this.id = nextId++;
        this.name = name;
        this.state = ProcessState.READY;
        this.currentAction = "初始化完成";
    }

    public static void resetCounter() {
        nextId = 1;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public ProcessState getState() {
        return state;
    }

    public void setState(ProcessState state) {
        this.state = state;
    }

    public String getCurrentAction() {
        return currentAction;
    }

    public void setCurrentAction(String currentAction) {
        this.currentAction = currentAction;
    }

    @Override
    public String toString() {
        return name + "(PID:" + id + ")[" + state.getDisplayName() + "]";
    }
}