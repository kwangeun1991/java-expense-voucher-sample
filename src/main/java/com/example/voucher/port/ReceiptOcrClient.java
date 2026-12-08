package com.example.voucher.port;

/** Reads a receipt image. A real adapter would call an OCR service. */
public interface ReceiptOcrClient {

    /** @throws OcrUnavailableException when the OCR service cannot be reached */
    OcrResult read(byte[] image);
}
