package com.code2job.code2job.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivateDetailsTest {

    @Test
    void takesOutContactDetailsAndKeepsThem() {
        var d = PrivateDetails.removeFrom("""
                Priya, priya.k@example.com, +91 98765 43210
                linkedin.com/in/priya and project https://github.com/priya/hostel.
                """);

        assertEquals("priya.k@example.com", d.email());
        assertEquals("+91 98765 43210", d.phone());
        assertEquals(List.of("linkedin.com/in/priya", "https://github.com/priya/hostel"), d.links());
        assertEquals("Priya, [email], [phone]\n[link1] and project [link2]\n", d.text());
    }

    @Test
    void yearsAndGradesAreNotPhoneNumbers() {
        String text = "2019 - 2023, 2023-2025, CGPA 8.1, 1200 users, 01/2020";
        assertEquals(text, PrivateDetails.removeFrom(text).text());
    }

    @Test
    void replacementTextWithDollarSignsIsSafe() {
        assertTrue(PrivateDetails.removeFrom("Saved $100 on 1234567890123456").text().contains("$100"));
    }

    @Test
    void hidesHardcodedSecretsButKeepsTheVariable() {
        assertEquals("String dbPassword = \"***hidden***\";", PrivateDetails.hideSecrets("String dbPassword = \"admin123\";"));
        assertEquals("api_key: '***hidden***'", PrivateDetails.hideSecrets("api_key: 'abc'"));
        assertEquals("String name = \"admin\";", PrivateDetails.hideSecrets("String name = \"admin\";"));
    }
}
