package com.eventmanagement.system;

import com.eventmanagement.system.repository.EmailDeliveryRepository;
import com.eventmanagement.system.service.EmailDeliveryQueue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class EmailDeliveryQueueTransactionTests {
    @Autowired private EmailDeliveryQueue emailDeliveryQueue;
    @Autowired private EmailDeliveryRepository emailDeliveryRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void failedOptionalEmailQueueWriteDoesNotPoisonCallerTransaction() {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        long queuedBefore = emailDeliveryRepository.count();

        Boolean callerTransactionCommitted = transactions.execute(status -> {
            assertThrows(RuntimeException.class, () -> emailDeliveryQueue.enqueue(
                    "participant@example.com", "x".repeat(301), "test notification"));
            assertFalse(status.isRollbackOnly());
            return true;
        });

        assertNotNull(callerTransactionCommitted);
        assertTrue(callerTransactionCommitted);
        assertEquals(queuedBefore, emailDeliveryRepository.count());
    }
}
