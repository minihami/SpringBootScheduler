package com.example.scheduler.model;

public enum ConnectionStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELED,
    DISCONNECTED;

    public boolean isActive() {
        return this == PENDING || this == ACCEPTED;
    }
}
