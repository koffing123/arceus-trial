{
  name: "First Principle",
  num: 2000494,
  gen: 9,
  rating: 4,
  flags: { breakable: 1 },
  onStart() {
    this.effectState.attunedType = null;
    this.effectState.attack = null;
    this.effectState.repeating = false;
    this.effectState.announced = false;
  },
  onSourceModifyDamage(damage, source, target, move) {
    if (source === target || move.category === "Status") return;
    const state = this.effectState;
    if (state.attack !== move) {
      state.attack = move;
      state.repeating = state.attunedType === move.type;
      state.announced = false;
    }
    if (state.repeating) return this.chainModify([2662, 4096]);
  },
  onDamagingHit(damage, target, source, move) {
    if (damage <= 0 || source === target || !target.hp) return;
    const state = this.effectState;
    state.attunedType = move.type;
    if (state.repeating && !state.announced) {
      state.announced = true;
      this.add("-activate", target, "ability: First Principle");
    }
  }
}
