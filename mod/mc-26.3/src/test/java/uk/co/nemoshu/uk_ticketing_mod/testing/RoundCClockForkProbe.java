package uk.co.nemoshu.uk_ticketing_mod.testing;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Separate-JVM agent probe. It performs no Minecraft interaction. */
public final class RoundCClockForkProbe {
    public static void main(String[] args) throws Exception {
        net.fabricmc.loader.impl.util.LoaderUtil.verifyClasspath();
        System.err.println("TEST ONLY Fabric verifyClasspath passed");
        try (var input = new BufferedReader(new InputStreamReader(System.in))) {
            while (input.readLine() != null) {
                System.out.println(Instant.now() + "|" + LocalDate.now(ZoneId.of("Europe/London"))
                        + "|" + System.currentTimeMillis());
                System.out.flush();
            }
        }
    }
}
