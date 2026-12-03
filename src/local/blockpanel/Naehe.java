package local.blockpanel;
/** Naeherungssensor, der nur nah und fern kennt. Jeder Wechsel zaehlt, der erste Wert nach dem Anmelden nicht. */
final class Naehe {
    private float vorher = Float.NaN;
    void neu() { vorher = Float.NaN; }
    boolean wechsel(float w) { boolean x = !Float.isNaN(vorher) && w != vorher; vorher = w; return x; }
}
