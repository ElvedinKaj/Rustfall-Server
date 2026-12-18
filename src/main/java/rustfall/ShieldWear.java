package rustfall;

final class ShieldWear {
    private ShieldWear() {
    }

    static int extra(Arsenal.Gun var0, double var1) {
        if (var0 == null || var0.range() == 0 || !Double.isFinite(var1) || var1 <= 0.0) {
            return 0;
        } else if (Arsenal.shotgun(var0)) {
            return Math.max(1, (int)Math.ceil(168.0 * Math.min(1.0, var1 / (var0.damage() * Arsenal.pelletCount(var0)))));
        } else {
            return var0.id().equals("glock17") ? 84 : 112;
        }
    }
}
