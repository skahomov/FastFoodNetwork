package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.time.Instant;

public interface PurchaseOrderCalendarPort {

	Instant now();

}
