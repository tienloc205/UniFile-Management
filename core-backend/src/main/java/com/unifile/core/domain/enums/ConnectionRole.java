package com.unifile.core.domain.enums;

public enum ConnectionRole {
    OWNER,
    EDITOR,
    VIEWER;

    public boolean canEdit() {
        return this == OWNER || this == EDITOR;
    }

    public boolean isOwner() {
        return this == OWNER;
    }
}
