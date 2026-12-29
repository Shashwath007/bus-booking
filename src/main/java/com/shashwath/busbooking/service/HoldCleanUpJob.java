package com.shashwath.busbooking.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HoldCleanUpJob {

    private static final Logger log = LoggerFactory.getLogger(HoldCleanUpJob.class);

    private final SeatHoldService seatHoldService;

    public HoldCleanUpJob(SeatHoldService seatHoldService) {
        this.seatHoldService = seatHoldService;
    }

    @Scheduled(
            initialDelayString = "${app.hold-clean-up-interval}",
            fixedDelayString = "${app.hold-clean-up-interval}")
    public void releaseExpiredHolds() {
        int released = seatHoldService.releaseExpiredHolds();
        if (released > 0) {
            log.info("Released expired seat holds: {}", released);
        }
    }
}
