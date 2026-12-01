package group3.la_panchina.models;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;


class AnnouncementModelValidationTest {
    
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll 
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private boolean violatesMessage(AnnouncementModel announcement) {
        Set<ConstraintViolation<AnnouncementModel>> violations = validator.validate(announcement);
        return violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("message"));
    }

    @Test 
    void constructorStoresTheMessage() {
        assertEquals("Closed Monday", new AnnouncementModel("Closed Monday").getMessage());
    }

    @Test 
    void createdNullUntilAnnouncementIsSaved() {
        assertNull(new AnnouncementModel("Hello").getCreatedAt());
    }

    @Test 
    void validAnnouncement() {
        assertTrue(validator.validate(new AnnouncementModel("Pizza nights on Fridays")).isEmpty());
    }

    @Test 
    void whitespaceOnlyRejected() {
        assertTrue(violatesMessage(new AnnouncementModel("     ")));
    }

    @Test 
    void emptyIsRejected() {
        assertTrue(violatesMessage(new AnnouncementModel("  ")));
    }

    @Test
    void nullMessageisrejected() {
        assertTrue(violatesMessage(new AnnouncementModel(null)));
    }

    @Test
    void maxCharMessageAllowed() {
        assertFalse(violatesMessage(new AnnouncementModel("a".repeat(280))));
    } 

    @Test 
    void overMaxIsRejected() {
        assertTrue(violatesMessage(new AnnouncementModel("a".repeat(281))));
    }
}
