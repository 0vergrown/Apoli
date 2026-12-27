package dev.overgrown.apoli.data.expr;

public final class ExprDamageContext {

    public static final int DAMAGE = ExprContext.slot("damage");
    public static final int ORIGINAL = ExprContext.slot("original_damage");
    public static final int PREVENTED = ExprContext.slot("prevented_damage");

    private ExprDamageContext() {}

    public record Previous(double damage, double original, double prevented) {
        public void restore() {
            ExprContext.pop(DAMAGE, damage);
            ExprContext.pop(ORIGINAL, original);
            ExprContext.pop(PREVENTED, prevented);
        }
    }

    public static Previous push(double damage, double original) {
        return new Previous(
            ExprContext.push(DAMAGE, damage),
            ExprContext.push(ORIGINAL, original),
            ExprContext.push(PREVENTED, Math.max(0.0, original - damage)));
    }
}
