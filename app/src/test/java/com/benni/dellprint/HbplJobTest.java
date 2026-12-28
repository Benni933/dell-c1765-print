package com.benni.dellprint;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HbplJobTest {
    @Test
    public void createsMonochromeJobWithA4PageParameters() {
        byte[] page = new byte[]{0x1B, 'P', 'S', 60, 1, 2, 3, 4};
        byte[] job = HbplJob.createJob(page, false);
        String text = new String(job, StandardCharsets.US_ASCII);
        assertTrue(text.contains("@PJL SET RENDERMODE=GRAYSCALE\r\n"));
        assertTrue(text.contains("@PJL SET RESOLUTION=600\r\n"));
        assertTrue(text.contains("@PJL ENTER LANGUAGE=HBPL\r\n"));
        assertTrue(text.endsWith("\u001B%-12345X@PJL EOJ\r\n"));
        int parameters = text.indexOf("\u001BJP");
        assertTrue(parameters >= 0);
        assertEquals(60, job[parameters + 3]);
        assertArrayEquals(page, java.util.Arrays.copyOfRange(job, parameters + 64,
                parameters + 64 + page.length));
    }

    @Test
    public void createsColorJob() {
        byte[] job = HbplJob.createJob(new byte[]{1, 2, 3}, true);
        String text = new String(job, StandardCharsets.US_ASCII);
        assertTrue(text.contains("@PJL SET RENDERMODE=COLOR\r\n"));
        assertTrue(text.contains("@PJL SET BITSPERPIXEL=1\r\n"));
    }
}
