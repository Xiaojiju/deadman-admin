-- 站内信草稿：sys_notification.status = draft | sent
ALTER TABLE sys_notification
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'sent' COMMENT '状态：draft-草稿 sent-已发送' AFTER priority;

UPDATE sys_notification SET status = 'sent' WHERE status IS NULL OR status = '';

CREATE INDEX idx_sys_notification_status_sender ON sys_notification (status, sender_user_id);
