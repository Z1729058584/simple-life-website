package com.example.memoryassistant.service;

public class GameSaveConflictException extends RuntimeException {
    public GameSaveConflictException() {
        super("云端游戏进度已变化，请比较本地与云端存档后选择，不会自动覆盖");
    }
}
