package com.example.stark_vms_server.dto.document;

import java.time.LocalDate;
import java.time.ZoneId;

public enum DocumentExpiry {
    EXPIRED, EXPIRING_SOON, VALID, NO_EXPIRY;

    public static final int WARNING_DAYS = 30;

    public static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Dhaka"));
    }

    public static DocumentExpiry at(LocalDate expiry, LocalDate today) {
        if (expiry == null) {
            return NO_EXPIRY;
        }
        if (expiry.isBefore(today)) {
            return EXPIRED;
        }
        return expiry.isAfter(today.plusDays(WARNING_DAYS)) ? VALID : EXPIRING_SOON;
    }
}
