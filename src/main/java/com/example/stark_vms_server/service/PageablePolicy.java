package com.example.stark_vms_server.service;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.pageOffsetTooLarge;
import static com.example.stark_vms_server.exception.GlobalExceptionHandler.unsortableProperty;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PageablePolicy {
    private PageablePolicy() {
    }

    public static Pageable stable(Pageable pageable, Set<String> fields) {
        if (pageable.isUnpaged()) {
            return pageable;
        }
        if (pageable.getOffset() > Integer.MAX_VALUE) {
            throw pageOffsetTooLarge();
        }
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!fields.contains(order.getProperty())) {
                throw unsortableProperty(order.getProperty());
            }
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
