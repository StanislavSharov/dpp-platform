package com.stanislavsharov.dpp.common.domain;

import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import com.stanislavsharov.dpp.batteryproductdata.api.dto.CreateBatteryProductDataRequest;
import com.stanislavsharov.dpp.product.domain.Product;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ManufacturingValidationTest {
    private static ValidatorFactory validators;
    private final Product product = mock(Product.class);

    @BeforeAll static void setUp() { validators = Validation.buildDefaultValidatorFactory(); }
    @AfterAll static void tearDown() { validators.close(); }

    static Stream<BigDecimal> invalidMeasurements() {
        return Stream.of(null, BigDecimal.ZERO, new BigDecimal("-1"), new BigDecimal("0.0000001"),
                new BigDecimal("1.0000000"), new BigDecimal("10000000000000"), new BigDecimal("1E+14"));
    }

    @ParameterizedTest
    @MethodSource("invalidMeasurements")
    void constructorUpdateAndDtoRejectSameMeasurements(BigDecimal value) {
        BatteryProductData data = new BatteryProductData(product, "LFP", BigDecimal.ONE, BigDecimal.TEN, BigDecimal.TEN);
        for (int field = 0; field < 3; field++) {
            BigDecimal voltage = field == 0 ? value : BigDecimal.ONE;
            BigDecimal capacity = field == 1 ? value : BigDecimal.TEN;
            BigDecimal energy = field == 2 ? value : BigDecimal.TEN;
            assertThrows(DomainValidationException.class, () -> new BatteryProductData(product, "LFP", voltage, capacity, energy));
            assertThrows(DomainValidationException.class, () -> data.updateDetails("Changed", voltage, capacity, energy));
            var request = new CreateBatteryProductDataRequest(UUID.randomUUID(), UUID.randomUUID(), "LFP", voltage, capacity, energy);
            assertFalse(validators.getValidator().validate(request).isEmpty());
            assertEquals("LFP", data.getChemistry());
            assertEquals(BigDecimal.ONE, data.getNominalVoltage());
            assertEquals(BigDecimal.TEN, data.getCapacityAh());
            assertEquals(BigDecimal.TEN, data.getEnergyWh());
        }
    }

    @Test
    void exactNumericBoundariesAreAcceptedWithoutRounding() {
        BigDecimal smallest = new BigDecimal("0.000001");
        BigDecimal largest = new BigDecimal("9999999999999.999999");
        BatteryProductData data = new BatteryProductData(product, "LFP", smallest, largest, BigDecimal.ONE);
        assertEquals(smallest, data.getNominalVoltage());
        assertEquals(largest, data.getCapacityAh());
        assertTrue(validators.getValidator().validate(new CreateBatteryProductDataRequest(
                UUID.randomUUID(), UUID.randomUUID(), "LFP", smallest, largest, BigDecimal.ONE)).isEmpty());
    }

    @Test
    void chemistryRulesMatchConstructionAndUpdate() {
        BatteryProductData data = new BatteryProductData(product, "LFP", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);
        for (String invalid : new String[]{null, "", " ", "x".repeat(256)}) {
            assertThrows(DomainValidationException.class, () -> new BatteryProductData(product, invalid, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
            assertThrows(DomainValidationException.class, () -> data.updateDetails(invalid, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
        }
        assertEquals("LFP", data.getChemistry());
    }

    @Test
    void versionValidationAndConflictHaveDistinctCodes() {
        assertEquals("expectedVersion", assertThrows(DomainValidationException.class,
                () -> ExpectedVersion.check(0, null)).getErrors().keySet().iterator().next());
        assertThrows(DomainValidationException.class, () -> ExpectedVersion.check(0, -1L));
        assertEquals(BusinessError.CONCURRENT_MODIFICATION, assertThrows(BusinessException.class,
                () -> ExpectedVersion.check(2, 1L)).getError());
        assertDoesNotThrow(() -> ExpectedVersion.check(2, 2L));
    }

    @Test
    void correctionChecksAreSharedAndBounded() {
        for (String invalid : new String[]{null, "", " ", "x".repeat(256)}) {
            assertThrows(DomainValidationException.class, () -> new NumberCorrection(invalid, "Reason", 0L));
        }
        for (String invalid : new String[]{null, "", " ", "x".repeat(1001)}) {
            assertThrows(DomainValidationException.class, () -> new NumberCorrection("NEW", invalid, 0L));
        }
        assertThrows(DomainValidationException.class, () -> new NumberCorrection("NEW", "Reason", null));
        NumberCorrection correction = new NumberCorrection("NEW", "Reason", 0L);
        assertEquals(BusinessError.NUMBER_UNCHANGED, assertThrows(BusinessException.class,
                () -> correction.checkAgainst("NEW", 0)).getError());
        assertEquals(BusinessError.CONCURRENT_MODIFICATION, assertThrows(BusinessException.class,
                () -> correction.checkAgainst("OLD", 1)).getError());
    }
}
