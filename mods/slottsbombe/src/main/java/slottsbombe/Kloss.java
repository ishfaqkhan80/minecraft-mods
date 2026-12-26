package slottsbombe;

/**
 * En blokk i slottet. Porten vender mot negativ z, og y = 0 er bakken.
 * Retning: 0 er mot porten (-z), 1 er +x, 2 er +z og 3 er -x. Orden er når den settes inn, fra 0 til 1.
 */
public record Kloss(int x, int y, int z, Stoff stoff, int retning, float orden) {}
