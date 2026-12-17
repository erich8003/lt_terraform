package lt.platform.notification.domain;

/** Comprobante de un pago procesado. */
public record Receipt(String orderId, String amount, String status, String occurredAt) {}
