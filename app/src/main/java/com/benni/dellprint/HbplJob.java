package com.benni.dellprint;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public final class HbplJob {
    private HbplJob() {
    }

    public static byte[] createJob(byte[] pageStream, boolean color) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        String header = "\u001B%-12345X@PJL JOB NAME=PRINTER\r\n"
                + "@PJL SET JOBATTR=\"USER:Android\"\r\n"
                + "@PJL SET JOBATTR=\"DOCU:Android\"\r\n"
                + "@PJL SET JOBATTR=\"OWNR:Android\"\r\n"
                + "@PJL SET DUPLEX=OFF\r\n"
                + "@PJL SET IWAMANUALDUP=OFF\r\n"
                + "@PJL SET MEDIASOURCE=0\r\n"
                + "@PJL SET RENDERMODE=" + (color ? "COLOR" : "GRAYSCALE") + "\r\n"
                + "@PJL SET RESOLUTION=600\r\n"
                + "@PJL SET BITSPERPIXEL=2\r\n"
                + "@PJL SET COPIES=1\r\n"
                + "@PJL ENTER LANGUAGE=HBPL\r\n";
        writeAscii(output, header);
        output.write(jobParameters(), 0, 64);
        output.write(pageStream, 0, pageStream.length);
        writeAscii(output, "\u001B%-12345X@PJL EOJ\r\n");
        return output.toByteArray();
    }

    private static byte[] jobParameters() {
        byte[] result = new byte[64];
        result[0] = 0x1B;
        result[1] = 'J';
        result[2] = 'P';
        result[3] = 60;
        writeLe32(result, 4, 0x01000001);
        return result;
    }

    private static void writeLe32(byte[] target, int offset, int value) {
        target[offset] = (byte) value;
        target[offset + 1] = (byte) (value >>> 8);
        target[offset + 2] = (byte) (value >>> 16);
        target[offset + 3] = (byte) (value >>> 24);
    }

    private static void writeAscii(ByteArrayOutputStream output, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.US_ASCII);
        output.write(bytes, 0, bytes.length);
    }
}
