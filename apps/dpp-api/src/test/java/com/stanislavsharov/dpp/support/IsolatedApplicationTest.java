package com.stanislavsharov.dpp.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.convention.TestBean;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

/** Local test infrastructure: no developer SMTP credentials or JWT key files. */
@SpringBootTest(properties = {
        "spring.mail.host=localhost", "spring.mail.port=1",
        "spring.mail.username=test", "spring.mail.password=test", "app.mail.from=test@example.com"
})
public abstract class IsolatedApplicationTest {
    private static final KeyPair KEYS = generateKeys();

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.stanislavsharov.dpp.auth.application.VerificationEmailSender emailSender;

    @TestBean(methodName = "privateKey")
    RSAPrivateKey rsaPrivateKey;
    @TestBean(methodName = "publicKey")
    RSAPublicKey rsaPublicKey;

    static RSAPrivateKey privateKey() { return (RSAPrivateKey) KEYS.getPrivate(); }
    static RSAPublicKey publicKey() { return (RSAPublicKey) KEYS.getPublic(); }

    private static KeyPair generateKeys() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (java.security.GeneralSecurityException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
