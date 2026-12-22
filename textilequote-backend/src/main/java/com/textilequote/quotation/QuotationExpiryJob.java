package com.textilequote.quotation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/** Daily job (and once at start-up, to catch up after downtime) that expires quotations past their validity. */
@Component
public class QuotationExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(QuotationExpiryJob.class);

    private final QuotationWorkflowService workflowService;
    private final Clock clock;

    public QuotationExpiryJob(QuotationWorkflowService workflowService, Clock clock) {
        this.workflowService = workflowService;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.quotation-expiry-cron:0 5 0 * * *}", zone = "${app.time-zone:Asia/Kolkata}")
    public void run() {
        try {
            workflowService.expireOverdue(LocalDate.now(clock));
        } catch (RuntimeException e) {
            log.error("Quotation expiry job failed", e);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }
}
