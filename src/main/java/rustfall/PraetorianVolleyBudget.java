package rustfall;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class PraetorianVolleyBudget {
    private final Map<UUID, Double> spent = new HashMap<>();

    void reset() {
        this.spent.clear();
    }

    double take(UUID var1, double var2, double var4) {
        if (Double.isFinite(var2) && !(var2 <= 0.0)) {
            double d0 = Double.isFinite(var4) ? Math.max(0.0, var4) : 20.0;
            double d1 = this.spent.getOrDefault(var1, 0.0);
            double d2 = Math.min(var2, Math.max(0.0, d0 - d1));
            if (d2 > 0.0) {
                this.spent.put(var1, d1 + d2);
            }

            return d2;
        } else {
            return 0.0;
        }
    }
}
