/*
 * @test
 * @summary Test bulk flat field load/store operations in Unsafe
 * @library /test/lib
 * @modules java.base/jdk.internal.misc
 * @run junit/othervm BulkFlatOpsTest
 */
import jdk.internal.misc.Unsafe;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;

public class BulkFlatOpsTest {
    static final Unsafe U = Unsafe.getUnsafe();

    static class AllPrimitives {
        int x = 10;
        long y = 20L;
        double z = 3.14;
        byte b = 42;
        short s = 100;
        float f = 1.5f;
        char c = 'A';
        boolean flag = true;
    }

    static class MixedFields {
        int id = 7;
        String name = "hello";
        long value = 99L;
    }

    static class NoPrimitives {
        String a = "x";
        Object b = new Object();
    }

    static class Parent {
        int parentField = 55;
    }

    static class Child extends Parent {
        int childField = 66;
    }

    static class GrandParent {
        int gpField = 11;
    }

    static class MiddleParent extends GrandParent {
        long mpField = 22L;
    }

    static class GrandChild extends MiddleParent {
        int gcField = 33;
        double gcDouble = 4.4;
        String ref = "ref";
    }
    
    @Test
    public void testFlatRegionMask() {
        long mask = U.flatRegionMask(AllPrimitives.class);
        assertTrue(mask > 0, "AllPrimitives should support bulk ops, got: " + mask);

        int base = (int)(mask & 0xFFFFFFFFL);
        int nbytes = (int)(mask >>> 32);
        assertTrue(base > 0, "base offset must be > 0, got: " + base);
        assertTrue(nbytes > 0, "nbytes must be > 0, got: " + nbytes);

        long noPrimMask = U.flatRegionMask(NoPrimitives.class);
        assertEquals(-1L, noPrimMask, "NoPrimitives should return -1");

        assertTrue(U.supportsBulkFlatOps(AllPrimitives.class), "should support bulk ops");
        assertFalse(U.supportsBulkFlatOps(NoPrimitives.class), "should not support bulk ops");
    }

    @Test
    public void teststoreFlatRegionToByteArray() {
        AllPrimitives src = new AllPrimitives();
        long mask = U.flatRegionMask(AllPrimitives.class);
        int nbytes = (int)(mask >>> 32);

        byte[] buf = new byte[nbytes + 16];
        U.storeFlatRegion(src, buf, 0);

        boolean hasNonZero = false;
        for(var b : buf) {
          if(hasNonZero = (b != 0)){
            break;
          }
        }

        assertTrue(hasNonZero, "stored bytes should contain non-zero data");
    }

    @Test
    public void testloadFlatRegionFromByteArray() throws Exception {
        AllPrimitives src = new AllPrimitives();
        long mask = U.flatRegionMask(AllPrimitives.class);
        int nbytes = (int)(mask >>> 32);

        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(src, buf, 0);

        AllPrimitives dst = (AllPrimitives) U.allocateInstance(AllPrimitives.class);
        U.loadFlatRegion(dst, buf, 0);

        assertEquals(src.x, dst.x, "x mismatch");
        assertEquals(src.y, dst.y, "y mismatch");
        assertEquals(src.z, dst.z, "z mismatch");
        assertEquals(src.b, dst.b, "b mismatch");
        assertEquals(src.s, dst.s, "s mismatch");
        assertEquals(src.f, dst.f, "f mismatch");
        assertEquals(src.c, dst.c, "c mismatch");
        assertEquals(src.flag, dst.flag, "flag mismatch");
    }

    @Test
    public void testRoundTrip() throws Exception {
        AllPrimitives src = new AllPrimitives();
        src.x = 42;
        src.y = Long.MAX_VALUE;
        src.z = Math.PI;
        src.b = -1;
        src.s = Short.MIN_VALUE;
        src.f = Float.MAX_VALUE;
        src.c = 'c';
        src.flag = false;

        long mask = U.flatRegionMask(AllPrimitives.class);
        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];

        U.storeFlatRegion(src, buf, 0);
        AllPrimitives dst = U.allocateInstanceWithFlatRegion(AllPrimitives.class, buf, 0);

        assertEquals(42, dst.x, "x");
        assertEquals(Long.MAX_VALUE, dst.y, "y");
        assertEquals(Math.PI, dst.z, "z");
        assertEquals((byte)-1, dst.b, "b");
        assertEquals(Short.MIN_VALUE, dst.s, "s");
        assertEquals(Float.MAX_VALUE, dst.f, "f");
        assertEquals('c', dst.c, "c");
        assertFalse(dst.flag, "flag");
    }

    @Test
    public void testRoundTripOffHeap() throws Exception {
        AllPrimitives src = new AllPrimitives();
        long mask = U.flatRegionMask(AllPrimitives.class);
        int nbytes = (int)(mask >>> 32);

        long addr = U.allocateMemory(nbytes);
        
        assumeTrue(addr > 0);
        
        try {
            U.storeFlatRegion(src, addr, 0);
            AllPrimitives dst = U.allocateInstanceWithFlatRegion(AllPrimitives.class, addr, 0);

            assertEquals(src.x, dst.x, "x off-heap mismatch");
            assertEquals(src.y, dst.y, "y off-heap mismatch");
            assertEquals(src.z, dst.z, 0.0, "z off-heap mismatch");
        } finally {
            U.freeMemory(addr);
        }
    }

    @Test
    public void testMixedFields() throws Exception {
        MixedFields src = new MixedFields();
        long mask = U.flatRegionMask(MixedFields.class);

	    assumeTrue(mask > 0);

        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(src, buf, 0);

        MixedFields dst = (MixedFields) U.allocateInstance(MixedFields.class);
        U.loadFlatRegion(dst, buf, 0);
        assertEquals(src.id, dst.id, "id mismatch");
        assertEquals(src.value, dst.value, "value mismatch");
        assertNull(dst.name, "reference field should remain null after allocateInstance");
    }

    @Test
    public void testNoPrimitives() {
        long mask = U.flatRegionMask(NoPrimitives.class);
        assertEquals(-1L, mask, "should return -1 for class with no primitives");
    }

    @Test
    public void testallocateInstanceWithFlatRegion() throws Exception {
        AllPrimitives src = new AllPrimitives();
        src.x = 999;
        src.y = 888L;

        long mask = U.flatRegionMask(AllPrimitives.class);
        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(src, buf, 0);

        AllPrimitives dst = U.allocateInstanceWithFlatRegion(AllPrimitives.class, buf, 0);
        assertEquals(src.x, dst.x, "allocateInstance x");
        assertEquals(src.y, dst.y, "allocateInstance y");
    }

    @Test
    public void testInheritedFields() throws Exception {
        Child child = new Child();
        long mask = U.flatRegionMask(Child.class);
        assertTrue(mask > 0, "Child should support bulk flat ops");

        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(child, buf, 0);

        Child dst = (Child)U.allocateInstance(Child.class);
        U.loadFlatRegion(dst, buf, 0);

        assertEquals(child.childField, dst.childField, "childField should be copied");
        assertEquals(child.parentField, dst.parentField, "parentField should be copied");
        assertTrue(nbytes >= 8, "nbytes should cover both int fields: " + nbytes);

        Parent parent = new Parent();
        
        long parentMask = U.flatRegionMask(Parent.class);
        assertTrue(parentMask > 0, "Parent should support bulk flat ops");

        int parentBytes = (int)(parentMask >>> 32);
        byte[] parentBuf = new byte[parentBytes];
        U.storeFlatRegion(parent, parentBuf, 0);
        
        Parent parentDst = (Parent) U.allocateInstance(Parent.class);
        U.loadFlatRegion(parentDst, parentBuf, 0);
        
        assertEquals(55, parentDst.parentField, "parentField round-trip");
    }
    
    @Test
    public void testallocateInstanceWithFlatRegionAndInheritance() throws Exception {
        Child child = new Child();
        long mask = U.flatRegionMask(Child.class);
        assertTrue(mask > 0, "Child should support bulk flat ops");

        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(child, buf, 0);

        Child rec = U.allocateInstanceWithFlatRegion(Child.class, buf, 0);

        assertEquals(child.childField, rec.childField, "childField should be copied");
        assertEquals(child.parentField, rec.parentField, "parentField should be copied");
    }

    @Test
    public void testDeepHierarchy() throws Exception {
        GrandChild gc = new GrandChild();
        long mask = U.flatRegionMask(GrandChild.class);
        assertTrue(mask > 0, "GrandChild should support bulk flat ops");

        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(gc, buf, 0);

        GrandChild dst = (GrandChild) U.allocateInstance(GrandChild.class);
        U.loadFlatRegion(dst, buf, 0);

        assertEquals(gc.gpField, dst.gpField, "gpField");
        assertEquals(gc.mpField, dst.mpField, "mpField");
        assertEquals(gc.gcField, dst.gcField, "gcField");
        assertEquals(gc.gcDouble, dst.gcDouble, "gcDouble");
        assertNotNull(gc.ref);
        assertNull(dst.ref, "ref should be null (allocateInstance)");
    }
    
    @Test
    public void testallocateInstanceWithFlatRegionAndDeepInheritance() throws Exception {
        GrandChild gc = new GrandChild();
        long mask = U.flatRegionMask(GrandChild.class);
        assertTrue(mask > 0, "GrandChild should support bulk flat ops");

        int nbytes = (int)(mask >>> 32);
        byte[] buf = new byte[nbytes];
        U.storeFlatRegion(gc, buf, 0);

        GrandChild rec = U.allocateInstanceWithFlatRegion(GrandChild.class, buf, 0);

        assertEquals(gc.gpField, rec.gpField, "gpField");
        assertEquals(gc.mpField, rec.mpField, "mpField");
        assertEquals(gc.gcField, rec.gcField, "gcField");
        assertEquals(gc.gcDouble, rec.gcDouble, "gcDouble");
        assertNotNull(gc.ref);
        assertNull(rec.ref, "parentField (an oop) initialized allocateInstanceWithFlatRegion!");
    }
}
