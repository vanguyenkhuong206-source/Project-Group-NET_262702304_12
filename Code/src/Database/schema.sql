-- ==========================================
--  NetChat - Database Schema (SQL Server)
--  Chay: sqlcmd -S localhost -U sa -P admin -i schema.sql
-- ==========================================

IF NOT EXISTS (SELECT name FROM sys.databases WHERE name = 'ltm_db')
    CREATE DATABASE ltm_db;
GO
USE ltm_db;
GO

-- ── Bang nguoi dung ───────────────────────────────────────────────────────────
IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='users' AND xtype='U')
CREATE TABLE users (
    id         INT IDENTITY(1,1) PRIMARY KEY,
    username   NVARCHAR(64)   NOT NULL UNIQUE,
    -- Luu SHA-256 hex cua mat khau (khong luu plain text)
    password   NVARCHAR(255)  NOT NULL,
    created_at DATETIME       NOT NULL DEFAULT GETDATE()
);
GO

-- Migration: Them cot avatar_path vao bang users neu chua co
-- Luu duong dan file avatar tren may Server, file nam trong thu muc avatars/
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('users') AND name = 'avatar_path'
)
    ALTER TABLE users ADD avatar_path NVARCHAR(255) NULL;
GO

-- ── Bang phong rieng ─────────────────────────────────────────────────────────
-- Luu persistent de sau khi restart server phong van con
IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='rooms' AND xtype='U')
CREATE TABLE rooms (
    room_id    NVARCHAR(32)   NOT NULL PRIMARY KEY,  -- 'R1', 'R2', ...
    room_name  NVARCHAR(128)  NOT NULL,
    creator    NVARCHAR(64)   NOT NULL,
    members    NVARCHAR(MAX)  NOT NULL,               -- 'alice,bob,charlie'
    created_at DATETIME       NOT NULL DEFAULT GETDATE()
);
GO

-- ── Bang tin nhan ─────────────────────────────────────────────────────────────
-- receiver:
--   'GROUP'       -> phong chung
--   username      -> DM (ten nguoi nhan)
--   'ROOM:roomId' -> phong rieng
IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='messages' AND xtype='U')
CREATE TABLE messages (
    id          INT IDENTITY(1,1) PRIMARY KEY,
    msg_id      NVARCHAR(64)   NOT NULL DEFAULT '',
    sender      NVARCHAR(64)   NOT NULL,
    receiver    NVARCHAR(128)  NOT NULL,
    content     NVARCHAR(MAX)  NOT NULL,
    sent_at     DATETIME       NOT NULL DEFAULT GETDATE(),  -- thoi diem gui thuc te
    is_recalled BIT            NOT NULL DEFAULT 0
);
GO

-- Migration: Them cot msg_type va file_name vao bang messages neu chua co
-- msg_type: 'TEXT' (mac dinh) | 'FILE' | 'FILE_FORWARD' | 'FORWARD'
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('messages') AND name = 'msg_type'
)
    ALTER TABLE messages ADD msg_type NVARCHAR(20) NOT NULL DEFAULT 'TEXT';
GO

-- file_name: ten file goc (chi co gia tri khi msg_type = 'FILE')
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('messages') AND name = 'file_name'
)
    ALTER TABLE messages ADD file_name NVARCHAR(256) NULL;
GO

-- file_size: kich thuoc file goc (bytes)
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('messages') AND name = 'file_size'
)
    ALTER TABLE messages ADD file_size BIGINT NULL;
GO

-- original_sender: dung khi msg_type = 'FORWARD' hoac 'FILE_FORWARD'
-- Luu ten nguoi gui goc de hien thi "Chuyen tiep tu [original_sender]"
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('messages') AND name = 'original_sender'
)
    ALTER TABLE messages ADD original_sender NVARCHAR(64) NULL;
GO

-- Index de query nhanh
IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name='idx_msg_receiver_time')
    CREATE INDEX idx_msg_receiver_time ON messages(receiver, sent_at DESC);
IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name='idx_msg_sender_time')
    CREATE INDEX idx_msg_sender_time ON messages(sender, sent_at DESC);
IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name='idx_msg_msgid')
    CREATE UNIQUE INDEX idx_msg_msgid ON messages(msg_id) WHERE msg_id != '';
GO

-- Tai khoan mau (mat khau = 123456, luu dang SHA-256 hex)
-- SHA-256("123456") = 8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92
IF NOT EXISTS (SELECT 1 FROM users WHERE username = 'alice')
    INSERT INTO users (username, password) VALUES
    ('alice',   '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92');
IF NOT EXISTS (SELECT 1 FROM users WHERE username = 'bob')
    INSERT INTO users (username, password) VALUES
    ('bob',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92');
IF NOT EXISTS (SELECT 1 FROM users WHERE username = 'charlie')
    INSERT INTO users (username, password) VALUES
    ('charlie', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92');
GO

PRINT 'Schema OK';
GO
