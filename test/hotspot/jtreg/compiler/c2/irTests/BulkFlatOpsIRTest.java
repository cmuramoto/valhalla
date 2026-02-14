/*
 * bash configure --with-debug-level=fastdebug --with-boot-jdk=/opt/java/jdk-25 --with-jtreg=/opt/java/jtreg --with-jmh=/opt/java/jmh 
 */
/*
 * @test BulkFlatOpsIRTest
 * @summary IR verification for bulk flat field C2 intrinsics (requires fastdebug build)
 * @modules java.base/jdk.internal.misc
 * @library /test/lib /
 * @run driver compiler.c2.irTests.BulkFlatOpsIRTest
 */

package compiler.c2.irTests;

import compiler.lib.ir_framework.*;
import jdk.internal.misc.Unsafe;

public class BulkFlatOpsIRTest {
    private static final Unsafe U = Unsafe.getUnsafe();

    public static void main(String[] args) {
        TestFramework.runWithFlags(
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:-UseCompactObjectHeaders", "-XX:-UseCompressedOops");
        TestFramework.runWithFlags(
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:-UseCompactObjectHeaders", "-XX:+UseCompressedOops");
        TestFramework.runWithFlags(
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:+UseCompactObjectHeaders", "-XX:-UseCompressedOops");
        TestFramework.runWithFlags(
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:+UseCompactObjectHeaders", "-XX:+UseCompressedOops");
    }

    static final class R1 {
        byte x;
    }

    @Test
    @IR(counts = {IRNode.CON_L, ">= 1"})
    @IR(failOn = {IRNode.CALL})
    static long testFlatRegionMask_R1() {
        return U.flatRegionMask(R1.class);
    }

    @Run(test = "testFlatRegionMask_R1")
    static void runTestFlatRegionMask_R1() throws Exception {
        testFlatRegionMask_R1();
    }

}