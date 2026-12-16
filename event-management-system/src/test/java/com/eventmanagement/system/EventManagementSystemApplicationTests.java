package com.eventmanagement.system;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.eventmanagement.system.service.FirebasePushService;
import com.eventmanagement.system.service.EventService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@SpringBootTest
class EventManagementSystemApplicationTests {
	@Autowired
	private FirebasePushService firebasePushService;
	@Autowired
	private EventService eventService;

	@Test
	void contextLoads() {
		Assertions.assertNotNull(firebasePushService);
	}

	@Test
	void publishedEventPagingAndSearchRunAgainstTestDatabase() {
		var pageable = PageRequest.of(0, 9, Sort.by(Sort.Direction.ASC, "eventDate"));
		Assertions.assertNotNull(eventService.getPublishedEvents(pageable));
		Assertions.assertNotNull(eventService.searchPublishedEvents("workshop", pageable));
	}

}
