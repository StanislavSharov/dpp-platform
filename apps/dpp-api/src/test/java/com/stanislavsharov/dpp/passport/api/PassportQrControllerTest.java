package com.stanislavsharov.dpp.passport.api;

import com.google.zxing.MultiFormatReader;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.passport.application.PassportService;
import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.qr.QrCodeService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PassportQrControllerTest {
    @Test
    void returnsPngContainingPublicPageUrl() throws Exception {
        var service = mock(PassportService.class);
        var passport = mock(Passport.class);
        UUID id = UUID.randomUUID();
        when(passport.getId()).thenReturn(id);
        when(service.findPublished(id)).thenReturn(passport);
        var mvc = MockMvcBuilders.standaloneSetup(new PassportController(service, new PassportMapper(),
                new QrCodeService(), "https://example.com///")).build();
        byte[] png = mvc.perform(get("/api/passports/{id}/qr", id)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andReturn().getResponse().getContentAsByteArray();
        var image = ImageIO.read(new ByteArrayInputStream(png));
        assertNotNull(image);
        var decoded = new MultiFormatReader().decode(new BinaryBitmap(
                new HybridBinarizer(new BufferedImageLuminanceSource(image))));
        assertEquals("https://example.com/p/" + id, decoded.getText());
        verify(service).findPublished(id);
    }

    @Test
    void unavailablePassportDoesNotGenerateQr() throws Exception {
        var service = mock(PassportService.class);
        var qr = mock(QrCodeService.class);
        UUID id = UUID.randomUUID();
        when(service.findPublished(id)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        var mvc = MockMvcBuilders.standaloneSetup(new PassportController(service, new PassportMapper(), qr,
                "https://example.com")).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/api/passports/{id}/qr", id)).andExpect(status().isNotFound());
        verifyNoInteractions(qr);
    }
}
