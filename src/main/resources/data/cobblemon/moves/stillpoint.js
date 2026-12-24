{
  name: "Stillpoint",
  num: -493184,
  accuracy: true,
  basePower: 0,
  category: "Status",
  pp: 5,
  priority: 0,
  flags: { heal: 1, snatch: 1 },
  onHit(target) {
    const healed = this.heal(Math.floor(target.maxhp / 3), target);
    const guarded = !target.volatiles["stillpoint"] && target.addVolatile("stillpoint");
    return healed || guarded;
  },
  condition: {
    duration: 2,
    noCopy: true,
    onSourceModifyDamage(damage, source, target, move) {
      if (source !== target && move.category !== "Status") {
        return this.chainModify([2867, 4096]);
      }
    },
    onDamagingHit(damage, target, source) {
      if (damage > 0 && source !== target) {
        target.removeVolatile("stillpoint");
        this.add("-activate", target, "move: Stillpoint");
      }
    }
  },
  target: "self",
  type: "Psychic"
}
