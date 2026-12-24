{
  name: "Ringbreak Edict",
  num: -493173,
  accuracy: 100,
  basePower: 70,
  category: "Special",
  pp: 10,
  priority: 0,
  flags: { protect: 1, mirror: 1 },
  onHit(target) {
    const positive = Object.fromEntries(
      Object.entries(target.boosts).filter(([, amount]) => amount > 0).map(([stat]) => [stat, 0])
    );
    if (!Object.keys(positive).length) return;
    target.setBoost(positive);
    this.add("-activate", target, "move: Ringbreak Edict");
  },
  target: "normal",
  type: "Fighting"
}
