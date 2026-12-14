/**
 * Mini 消息队列 —— 对应 AOSP 的 android.os.MessageQueue
 *
 * 真实队列是"按 when 排序的单链表"；Looper 取消息时如果队列空或没到点，
 * 会通过 native epoll 休眠（不占 CPU）。本实验简化为 2ms 轮询模拟，
 * 重点是"按时间排序"这条语义。
 */
public class MessageQueue {
    private Msg head;
    private boolean quit = false;

    /**
     * 把消息插入队列。
     *
     * 队列必须保持 whenMillis 升序；whenMillis 相等的消息排在其后（先来先执行）。
     * 这条规则是"延迟消息到点才执行、多条消息按到期先后执行"的根基。
     *
     * @return true 表示队头发生了变化（真实实现会借此唤醒休眠中的 looper）
     */
    public boolean enqueueMessage(Msg msg) {
        // ┌──────────────────────────────────────────────┐
        // │  TODO(human): 实现按时间排序的链表插入           │
        // └──────────────────────────────────────────────┘
        // throw new UnsupportedOperationException("TODO(human): 等你来实现 enqueueMessage");
        Msg pre = null;
        Msg cur = head;
        // 找到第一个比 msg.whenMillis 大的节点，插在它前面
        while(cur != null && cur.whenMillis <= msg.whenMillis){
            pre = cur;
            cur = cur.next;
        }
        
        // 插入到队列中
        if(pre == null){
            // 插入到队头
            msg.next = head;
            head = msg;
            return true;
        }else{
            // 插入到 pre 和 cur 之间
            pre.next = msg;
            msg.next = cur;
            return false;
        }
    }

    /**
     * Looper 循环调用：取出"到期"的队头消息；quit 后返回 null 让 loop() 退出。
     * 真实实现在这里 nativePollOnce 休眠到下一条消息的 when（不占 CPU），
     * 我们用轮询模拟：每 2ms 看一眼。
     */
    public Msg next() {
        while (true) {
            if (quit) return null;
            Msg h = head;
            if (h != null && h.whenMillis <= System.currentTimeMillis()) {
                head = h.next;
                return h;
            }
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                return null;
            }
        }
    }

    public void quit() {
        quit = true;
    }
}
