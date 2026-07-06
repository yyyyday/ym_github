// ==================== 全局工具 ====================
const API_BASE = '';
let sseConnections = {};

function log(containerId, message, type = 'info') {
    const container = document.getElementById(containerId);
    if (!container) return;
    const time = new Date().toLocaleTimeString('zh-CN', { hour12: false });
    const entry = document.createElement('div');
    entry.className = 'log-entry';
    entry.innerHTML = `<span class="log-time">[${time}]</span> <span class="log-${type}">${message}</span>`;
    container.appendChild(entry);
    container.scrollTop = container.scrollHeight;
}

function clearLog(containerId) {
    const container = document.getElementById(containerId);
    if (container) container.innerHTML = '<div class="log-title">📋 事件日志</div>';
}

function showError(title, msg) {
    alert(msg);
}

function setButtons(section, running) {
    document.querySelectorAll(`#tab-${section} .btn-start`).forEach(b => b.disabled = running);
    document.querySelectorAll(`#tab-${section} .btn-stop`).forEach(b => b.disabled = !running);
}

// ==================== 标签切换 ====================
document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));
        btn.classList.add('active');
        document.getElementById('tab-' + btn.dataset.tab).classList.add('active');
    });
});

// ==================== SSE 连接管理 ====================
function connectSSE(section, logId) {
    if (sseConnections[section]) {
        sseConnections[section].close();
    }
    const es = new EventSource(`${API_BASE}/api/${section}/events`);
    sseConnections[section] = es;

    es.addEventListener('connected', () => {
        log(logId, `SSE 实时连接已建立`, 'info');
    });

    es.addEventListener('simulation-event', (e) => {
        try {
            const data = JSON.parse(e.data);
            const msg = data.message || '';
            let type = 'info';
            if (msg.includes('错误') || msg.includes('异常')) type = 'error';
            else if (msg.includes('阻塞') || msg.includes('等待')) type = 'warn';
            log(logId, msg, type);
        } catch (err) {
            log(logId, e.data, 'info');
        }
    });

    es.onerror = () => {
        log(logId, 'SSE 连接断开，尝试重连...', 'warn');
    };
}

function disconnectSSE(section) {
    if (sseConnections[section]) {
        sseConnections[section].close();
        delete sseConnections[section];
    }
}

// ==================== 管道 (Pipe) ====================
let pipeDataList = [];

function addPipeData() {
    const input = document.getElementById('pipe-input');
    const text = input.value.trim();
    if (!text) { showError('', '请输入要写入管道的数据'); return; }
    pipeDataList.push(text);
    input.value = '';
    renderPipeDataList();
}

function renderPipeDataList() {
    const container = document.getElementById('pipe-data-list');
    container.innerHTML = pipeDataList.map(d => `<span class="data-tag">${d}</span>`).join('');
}

async function startPipe() {
    if (pipeDataList.length === 0) { showError('', '请先添加要写入管道的数据'); return; }
    clearLog('pipe-log');
    setButtons('pipe', true);
    try {
        const resp = await fetch(`${API_BASE}/api/pipe/start`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ data: pipeDataList })
        });
        const result = await resp.json();
        if (!result.success) { showError('', result.message); setButtons('pipe', false); return; }
        log('pipe-log', result.message, 'info');
        connectSSE('pipe', 'pipe-log');
        startPolling('pipe');
    } catch (e) { showError('', '请求失败: ' + e.message); setButtons('pipe', false); }
}

async function stopPipe() {
    try {
        const resp = await fetch(`${API_BASE}/api/pipe/stop`, { method: 'POST' });
        const result = await resp.json();
        log('pipe-log', result.message, 'warn');
        disconnectSSE('pipe');
        stopPolling('pipe');
        setButtons('pipe', false);
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

function resetPipe() {
    pipeDataList = [];
    document.getElementById('pipe-data-list').innerHTML = '';
    document.getElementById('pipe-input').value = '';
    clearLog('pipe-log');
    disconnectSSE('pipe');
    stopPolling('pipe');
    setButtons('pipe', false);
    document.getElementById('pipe-writer-status').textContent = '就绪';
    document.getElementById('pipe-reader-status').textContent = '就绪';
    document.getElementById('pipe-buffer-status').textContent = '0/5';
    document.querySelectorAll('#pipe-slots .slot').forEach(s => s.className = 'slot empty');
}

// ==================== 消息队列 (MQ) ====================
async function startMQ() {
    clearLog('mq-log');
    setButtons('mq', true);
    try {
        const resp = await fetch(`${API_BASE}/api/message-queue/start`, { method: 'POST' });
        const result = await resp.json();
        if (!result.success) { showError('', result.message); setButtons('mq', false); return; }
        log('mq-log', result.message, 'info');
        connectSSE('message-queue', 'mq-log');
        startPolling('message-queue');
    } catch (e) { showError('', '请求失败: ' + e.message); setButtons('mq', false); }
}

async function stopMQ() {
    try {
        const resp = await fetch(`${API_BASE}/api/message-queue/stop`, { method: 'POST' });
        const result = await resp.json();
        log('mq-log', result.message, 'warn');
        disconnectSSE('message-queue');
        stopPolling('message-queue');
        setButtons('mq', false);
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

async function sendMQ() {
    const content = document.getElementById('mq-input').value.trim();
    const priority = parseInt(document.getElementById('mq-priority').value);
    if (!content) { showError('', '请输入消息内容'); return; }
    try {
        const resp = await fetch(`${API_BASE}/api/message-queue/send`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ content, priority })
        });
        const result = await resp.json();
        log('mq-log', result.message, result.success ? 'info' : 'error');
        document.getElementById('mq-input').value = '';
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

async function receiveMQ() {
    try {
        const resp = await fetch(`${API_BASE}/api/message-queue/receive`, { method: 'POST' });
        const result = await resp.json();
        log('mq-log', result.message, result.success ? 'info' : 'warn');
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

function resetMQ() {
    document.getElementById('mq-input').value = '';
    clearLog('mq-log');
    disconnectSSE('message-queue');
    stopPolling('message-queue');
    setButtons('mq', false);
    document.getElementById('mq-sender-status').textContent = '就绪';
    document.getElementById('mq-receiver-status').textContent = '就绪';
    document.getElementById('mq-queue-status').textContent = '0/10';
    document.getElementById('mq-items').innerHTML = '';
}

// ==================== 共享内存 (SHM) ====================
async function startSHM() {
    const processCount = parseInt(document.getElementById('shm-process-count').value);
    clearLog('shm-log');
    setButtons('shm', true);
    try {
        const resp = await fetch(`${API_BASE}/api/shared-memory/start`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ processCount })
        });
        const result = await resp.json();
        if (!result.success) { showError('', result.message); setButtons('shm', false); return; }
        log('shm-log', result.message, 'info');
        connectSSE('shared-memory', 'shm-log');
        startPolling('shared-memory');
    } catch (e) { showError('', '请求失败: ' + e.message); setButtons('shm', false); }
}

async function stopSHM() {
    try {
        const resp = await fetch(`${API_BASE}/api/shared-memory/stop`, { method: 'POST' });
        const result = await resp.json();
        log('shm-log', result.message, 'warn');
        disconnectSSE('shared-memory');
        stopPolling('shared-memory');
        setButtons('shm', false);
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

async function writeSHM() {
    const writerSelect = document.getElementById('shm-writer-select');
    const writerIndex = parseInt(writerSelect.value);
    const content = document.getElementById('shm-input').value.trim();
    if (writerIndex === 0) { showError('', '请选择写入进程'); return; }
    if (!content) { showError('', '请输入要写入的内容'); return; }
    try {
        const resp = await fetch(`${API_BASE}/api/shared-memory/write`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ content, writerIndex: writerIndex - 1 })
        });
        const result = await resp.json();
        log('shm-log', result.message, result.success ? 'info' : 'error');
        document.getElementById('shm-input').value = '';
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

async function readSHM() {
    const readerSelect = document.getElementById('shm-reader-select');
    const readerIndex = parseInt(readerSelect.value);
    if (readerIndex === 0) { showError('', '请选择读取进程'); return; }
    try {
        const resp = await fetch(`${API_BASE}/api/shared-memory/read`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ readerIndex: readerIndex - 1 })
        });
        const result = await resp.json();
        log('shm-log', result.message, 'info');
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

function resetSHM() {
    document.getElementById('shm-input').value = '';
    document.getElementById('shm-writer-select').innerHTML = '<option value="0">选择写入进程</option>';
    document.getElementById('shm-reader-select').innerHTML = '<option value="0">选择读取进程</option>';
    clearLog('shm-log');
    disconnectSSE('shared-memory');
    stopPolling('shared-memory');
    setButtons('shm', false);
    document.getElementById('shm-process-count-status').textContent = '2';
    document.getElementById('shm-memory-status').textContent = '64 字节';
    document.getElementById('shm-writer-status').textContent = '无';
    document.getElementById('shm-content').textContent = '(等待写入)';
    document.getElementById('shm-last-writer').textContent = '无';
    document.getElementById('shm-last-updated').textContent = '从未';
    document.getElementById('shm-procs-grid').innerHTML = '';
    document.getElementById('shm-procs-grid-read').innerHTML = '';
}

// ==================== 信号量 (Semaphore) ====================
async function startSem() {
    const processCount = parseInt(document.getElementById('sem-process-count').value);
    const permits = parseInt(document.getElementById('sem-permits-count').value);
    clearLog('sem-log');
    setButtons('sem', true);
    try {
        const resp = await fetch(`${API_BASE}/api/semaphore/start`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ processCount, permits })
        });
        const result = await resp.json();
        if (!result.success) { showError('', result.message); setButtons('sem', false); return; }
        log('sem-log', result.message, 'info');
        connectSSE('semaphore', 'sem-log');
        startPolling('semaphore');
    } catch (e) { showError('', '请求失败: ' + e.message); setButtons('sem', false); }
}

async function stopSem() {
    try {
        const resp = await fetch(`${API_BASE}/api/semaphore/stop`, { method: 'POST' });
        const result = await resp.json();
        log('sem-log', result.message, 'warn');
        disconnectSSE('semaphore');
        stopPolling('semaphore');
        setButtons('sem', false);
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

function resetSem() {
    clearLog('sem-log');
    disconnectSSE('semaphore');
    stopPolling('semaphore');
    setButtons('sem', false);
    document.getElementById('sem-permits-status').textContent = '1';
    document.getElementById('sem-queue-status').textContent = '0';
    document.getElementById('sem-resource-status').textContent = '0';
    document.getElementById('sem-resource-value').textContent = '0';
    document.getElementById('sem-permits').textContent = '1';
    document.getElementById('sem-queue').textContent = '0';
    document.querySelectorAll('.sem-proc').forEach(p => {
        p.className = 'sem-proc';
        p.querySelector('.sem-state').textContent = '就绪';
    });
}

// ==================== Socket ====================
async function startSocket() {
    clearLog('socket-log');
    setButtons('socket', true);
    try {
        const resp = await fetch(`${API_BASE}/api/socket/start`, { method: 'POST' });
        const result = await resp.json();
        if (!result.success) { showError('', result.message); setButtons('socket', false); return; }
        log('socket-log', result.message, 'info');
        connectSSE('socket', 'socket-log');
        startPolling('socket');
    } catch (e) { showError('', '请求失败: ' + e.message); setButtons('socket', false); }
}

async function stopSocket() {
    try {
        const resp = await fetch(`${API_BASE}/api/socket/stop`, { method: 'POST' });
        const result = await resp.json();
        log('socket-log', result.message, 'warn');
        disconnectSSE('socket');
        stopPolling('socket');
        setButtons('socket', false);
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

async function sendSocketMsg() {
    const msg = document.getElementById('socket-input').value.trim();
    if (!msg) { showError('', '请输入消息内容'); return; }
    try {
        const resp = await fetch(`${API_BASE}/api/socket/send`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ message: msg })
        });
        const result = await resp.json();
        log('socket-log', result.message, result.success ? 'info' : 'error');
        document.getElementById('socket-input').value = '';
    } catch (e) { showError('', '请求失败: ' + e.message); }
}

function suggestSocketMsg() {
    const suggestions = ['GET /index.html', 'POST /api/data', 'GET /status', 'PUT /update', 'DELETE /item'];
    const current = suggestions[Math.floor(Math.random() * suggestions.length)];
    document.getElementById('socket-input').value = current;
}

function resetSocket() {
    document.getElementById('socket-input').value = '';
    clearLog('socket-log');
    disconnectSSE('socket');
    stopPolling('socket');
    setButtons('socket', false);
    document.getElementById('socket-server-status').textContent = '未启动';
    document.getElementById('socket-client-status').textContent = '未启动';
    document.getElementById('socket-conn-status-text').textContent = '未连接';
    document.getElementById('sock-conn-status').textContent = '未连接';
}

// ==================== 轮询状态更新 ====================
const pollingIntervals = {};

function startPolling(section) {
    const mapKey = {
        'pipe': { api: 'pipe', ids: ['pipe-writer-status','pipe-reader-status','pipe-buffer-status'], fn: updatePipeUI },
        'message-queue': { api: 'message-queue', ids: ['mq-sender-status','mq-receiver-status','mq-queue-status'], fn: updateMQUI },
        'shared-memory': { api: 'shared-memory', ids: ['shm-writer-status','shm-reader-status','shm-memory-status'], fn: updateSHMUI },
        'semaphore': { api: 'semaphore', ids: ['sem-permits-status','sem-queue-status','sem-resource-status'], fn: updateSemUI },
        'socket': { api: 'socket', ids: ['socket-server-status','socket-client-status','socket-conn-status-text'], fn: updateSocketUI }
    };
    const cfg = mapKey[section];
    if (!cfg) return;

    pollingIntervals[section] = setInterval(async () => {
        try {
            const resp = await fetch(`${API_BASE}/api/${cfg.api}/status`);
            const status = await resp.json();
            cfg.fn(status);
            if (!status.running) {
                // 消息队列和共享内存允许在自动模拟完成后继续手动操作，保持轮询
                if (section !== 'message-queue' && section !== 'shared-memory') {
                    stopPolling(section);
                    setButtons(section, false);
                }
            }
        } catch (e) { /* ignore polling errors */ }
    }, 400);
}

function stopPolling(section) {
    if (pollingIntervals[section]) {
        clearInterval(pollingIntervals[section]);
        delete pollingIntervals[section];
    }
}

// ==================== UI 更新函数 ====================
function updatePipeUI(status) {
    setText('pipe-writer-status', `${status.writerProcess.state} | ${status.writerProcess.action}`);
    setText('pipe-reader-status', `${status.readerProcess.state} | ${status.readerProcess.action}`);
    setText('pipe-buffer-status', `${status.bufferSize}/${status.capacity}`);

    // 更新缓冲区插槽
    const slots = document.querySelectorAll('#pipe-slots .slot');
    slots.forEach((slot, i) => {
        slot.className = i < status.bufferSize ? 'slot filled' : 'slot empty';
    });
}

function updateMQUI(status) {
    setText('mq-sender-status', `${status.senderProcess.state} | ${status.senderProcess.action}`);
    setText('mq-receiver-status', `${status.receiverProcess.state} | ${status.receiverProcess.action}`);
    setText('mq-queue-status', `${status.messageCount}/${status.maxMessages}`);

    const container = document.getElementById('mq-items');
    container.innerHTML = status.messages.map(m =>
        `<div class="queue-item">[优先级${m.priority}] ${m.content} (来自${m.sender})</div>`
    ).join('');
}

function updateSHMUI(status) {
    setText('shm-process-count-status', status.processCount);
    setText('shm-memory-status', `${status.memorySize} 字节`);
    setText('shm-writer-status', status.lastWriter);
    document.getElementById('shm-content').textContent = status.memoryContent || '(空白)';
    document.getElementById('shm-last-writer').textContent = status.lastWriter;
    document.getElementById('shm-last-updated').textContent = status.lastUpdated || '从未';

    const writerGrid = document.getElementById('shm-procs-grid');
    const readerGrid = document.getElementById('shm-procs-grid-read');
    const writerSelect = document.getElementById('shm-writer-select');
    const readerSelect = document.getElementById('shm-reader-select');

    const writers = [];
    const readers = [];
    const writerOptions = ['<option value="0">选择写入进程</option>'];
    const readerOptions = ['<option value="0">选择读取进程</option>'];

    (status.processes || []).forEach((proc, index) => {
        const isWriter = index % 2 === 0;
        const item = `<div class="shm-proc-item ${isWriter ? 'writer' : 'reader'} ${proc.state.toLowerCase()}">
            <div class="shm-proc-name">${proc.name}</div>
            <div class="shm-proc-state">${proc.state} | ${proc.action}</div>
        </div>`;

        if (isWriter) {
            writers.push(item);
            writerOptions.push(`<option value="${index + 1}">${proc.name}</option>`);
        } else {
            readers.push(item);
            readerOptions.push(`<option value="${index + 1}">${proc.name}</option>`);
        }
    });

    writerGrid.innerHTML = writers.join('');
    readerGrid.innerHTML = readers.join('');
    writerSelect.innerHTML = writerOptions.join('');
    readerSelect.innerHTML = readerOptions.join('');
}

function updateSemUI(status) {
    setText('sem-permits-status', status.availablePermits);
    setText('sem-queue-status', status.queueLength);
    setText('sem-resource-status', status.sharedResource);
    document.getElementById('sem-permits').textContent = status.availablePermits;
    document.getElementById('sem-queue').textContent = status.queueLength;
    document.getElementById('sem-resource-value').textContent = status.sharedResource;

    // 更新进程块状态
    const procs = document.querySelectorAll('.sem-proc');
    procs.forEach(el => {
        const pid = el.dataset.pid;
        const procData = status.processes.find(p => p.name.includes(pid));
        if (procData) {
            el.className = 'sem-proc ' + procData.state.toLowerCase();
            el.querySelector('.sem-state').textContent = procData.state + ' | ' + procData.action;
        }
    });
}

function updateSocketUI(status) {
    setText('socket-server-status', `${status.serverProcess.state} | ${status.serverProcess.action}`);
    setText('socket-client-status', `${status.clientProcess.state} | ${status.clientProcess.action}`);
    setText('socket-conn-status-text', status.connectionState);
    document.getElementById('sock-conn-status').textContent = status.connectionState;
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}