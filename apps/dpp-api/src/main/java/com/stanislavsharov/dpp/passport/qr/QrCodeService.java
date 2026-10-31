package com.stanislavsharov.dpp.passport.qr;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
public class QrCodeService {

    public byte[] generatePng(String url)throws WriterException {

        BitMatrix matrix = new QRCodeWriter().encode(
                url,
                BarcodeFormat.QR_CODE,
                350,
                350
        );
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            MatrixToImageWriter.writeToStream(matrix, "PNG", outputStream);

            return outputStream.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Помилка під час конвертації QR-коду в PNG", e);
        }

    }

}
