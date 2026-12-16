package com.eventmanagement.system.controller;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PublicEventPagingTests {
    @Test
    void pageRequestsAreBoundedAndDateOrdered() {
        Pageable page = PublicEventController.createPageable(-4, 500);

        assertEquals(0, page.getPageNumber());
        assertEquals(30, page.getPageSize());
        assertEquals("eventDate", page.getSort().iterator().next().getProperty());
    }
}
