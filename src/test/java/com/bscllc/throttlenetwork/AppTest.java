package com.bscllc.throttlenetwork;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class AppTest {

    @Test
    void mainRunsWithoutException() {
        assertDoesNotThrow(() -> App.main(new String[]{}));
    }
}
