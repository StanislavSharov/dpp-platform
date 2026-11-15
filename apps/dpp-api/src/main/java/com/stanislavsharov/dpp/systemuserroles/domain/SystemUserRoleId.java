package com.stanislavsharov.dpp.systemuserroles.domain;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class SystemUserRoleId implements Serializable {

    private UUID user;
    private SystemRole role;

    public SystemUserRoleId() {
    }

    public SystemUserRoleId(UUID user, SystemRole role) {
        this.user = user;
        this.role = role;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;

        if (!(o instanceof SystemUserRoleId that)) {
            return false;
        }

        return Objects.equals(user, that.user)
                && role == that.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(user, role);
    }
}