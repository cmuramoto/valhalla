/*
 * bash configure --with-debug-level=fastdebug --with-boot-jdk=/opt/java/jdk-25 --with-jtreg=/opt/java/jtreg --with-jmh=/opt/java/jmh 
 */
/*
 * @test BulkFlatOpsIRTest
 * @summary IR verification for bulk flat field C2 intrinsics (requires fastdebug build)
 * @enablePreview
 * @modules java.base/jdk.internal.misc
 *          java.base/jdk.internal.vm.annotation 
 * @library /test/lib /
 * @run main/othervm compiler.c2.irTests.BulkFlatOpsIRTest
 */

package compiler.c2.irTests;

import compiler.lib.ir_framework.*;
import jdk.internal.misc.Unsafe;
import jdk.internal.vm.annotation.LooselyConsistentValue;
import jdk.internal.vm.annotation.NullRestricted;

public class BulkFlatOpsIRTest {
    private static final Unsafe U = Unsafe.getUnsafe();

    public static void main(String[] args) {
        TestFramework.runWithFlags(
            "--enable-preview",
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:-UseCompactObjectHeaders", "-XX:-UseCompressedOops");
        TestFramework.runWithFlags(
            "--enable-preview",
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:-UseCompactObjectHeaders", "-XX:+UseCompressedOops");
        TestFramework.runWithFlags(
            "--enable-preview",
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:+UseCompactObjectHeaders", "-XX:-UseCompressedOops");
        TestFramework.runWithFlags(
            "--enable-preview",
            "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
            "-XX:+UseCompactObjectHeaders", "-XX:+UseCompressedOops");
    }

    static final class Empty {

    }

    static final class JustOops {
        Object x;
    }

    static final class R1 {
        byte x;
    }

    @LooselyConsistentValue
    static value class Point {
        long x;
        long y;

        Point(long x, long y){
            this.x = x;
            this.y = y;
            super();
        }
    }

    static final class Rectangle {
        @NullRestricted
        Point a;
        @NullRestricted
        Point b;
        @NullRestricted
        Point c;
        @NullRestricted
        Point d;

        Rectangle(Point a, Point b, Point c, Point d){
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            super();
        }
    }

    static Rectangle rect = new Rectangle(
        new Point(0, 0),
        new Point(0, 1),
        new Point(1, 0), 
        new Point(1, 1));

    static Empty empty = new Empty();
    static JustOops justOops = new JustOops();    

    static byte[] scratch = new byte[1024];
    static long addr = U.allocateMemory(1024);

    @Test
    @IR(counts = {IRNode.CON_L, ">= 1"})
    @IR(failOn = {IRNode.CALL})
    static long testFlatRegionMask_R1() {
        return U.flatRegionMask(R1.class);
    }

    @Test
    @IR(applyIfCPUFeatureAnd = {"avx2", "true", "avx512f", "false"}, counts = {IRNode.STORE_VECTOR, "= 2"})
    @IR(failOn = {IRNode.STORE_L, IRNode.STORE_I, IRNode.STORE_C, IRNode.STORE_B, IRNode.CALL_OF, "unsafe_arraycopy"})
    static void testFlatRegionStoreOnHeap_R64() {
        U.storeFlatRegion(rect, scratch,0);
    }

    @Test
    @IR(applyIfCPUFeatureAnd = {"avx2", "true", "avx512f", "false"}, counts = {IRNode.STORE_VECTOR, "= 2"})
    @IR(failOn = {IRNode.STORE_L, IRNode.STORE_I, IRNode.STORE_C, IRNode.STORE_B, IRNode.CALL_OF, "unsafe_arraycopy"})
    static void testFlatRegionStoreOffHeap_R64() {
        U.storeFlatRegion(rect, addr,0);
    }

    @Test
    @IR(failOn = {
        IRNode.STORE_VECTOR, IRNode.LOAD_I, IRNode.LOAD_S, IRNode.LOAD_B,
        IRNode.CALL_OF, "unsafe_arraycopy",
        IRNode.CALL_OF, "loadFlatFields"})
    static void testLoadOnEmpty() {
        U.loadFlatRegion(empty, addr, 0);
    }

    @Test
    @IR(failOn = {
        IRNode.STORE_VECTOR, IRNode.LOAD_I, IRNode.LOAD_S, IRNode.LOAD_B,
        IRNode.CALL_OF, "unsafe_arraycopy",
        IRNode.CALL_OF, "loadFlatFields"})
    static void testLoadOnJustOops() {
        U.loadFlatRegion(justOops, addr, 0);
    }

    @Test
    @IR(failOn = {
        IRNode.STORE_VECTOR, IRNode.LOAD_I, IRNode.LOAD_S, IRNode.LOAD_B,
        IRNode.CALL_OF, "unsafe_arraycopy",
        IRNode.CALL_OF, "loadFlatFields"})
    static void testStoreOnEmpty() {
        U.storeFlatRegion(empty, addr, 0);
    }

    @Test
    @IR(failOn = {
        IRNode.STORE_VECTOR, IRNode.LOAD_I, IRNode.LOAD_S, IRNode.LOAD_B,
        IRNode.CALL_OF, "unsafe_arraycopy",
        IRNode.CALL_OF, "loadFlatFields"})
    static void testStoreOnJustOops() {
        U.storeFlatRegion(justOops, addr, 0);
    }

    @Run(test = "testFlatRegionMask_R1")
    static void runTestFlatRegionMask_R1() throws Exception {
        testFlatRegionMask_R1();
    }

}