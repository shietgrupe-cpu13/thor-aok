package org.openaok.game;

public class MobileGeometryTest {
    private static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        float[] phone = MobileGeometry.safe(2712, 1220, 90, 0, 0, 0, 13);
        check(phone[0] == 103 && phone[2] == 2699 && phone[3] == 1207);
        float[] reverse = MobileGeometry.safe(2712, 1220, 0, 0, 90, 0, 13);
        check(reverse[0] == 13 && reverse[2] == 2609);
        float[] tablet = MobileGeometry.safe(1600, 1200, 0, 0, 0, 0, 8);
        check(tablet[2] > tablet[0] && tablet[3] > tablet[1]);
        check(!MobileGeometry.wrapHeader(834, 1));
        check(MobileGeometry.wrapHeader(480, 1));
        check(MobileGeometry.fraction(-1, 10, 20) == 0);
        check(MobileGeometry.fraction(40, 10, 20) == 1);
        check(MobileGeometry.fraction(20, 10, 20) == .5f);
        check(MobileGeometry.fraction(20, 10, 0) == 0);
        System.out.println("Mobile geometry checks passed");
    }
}
