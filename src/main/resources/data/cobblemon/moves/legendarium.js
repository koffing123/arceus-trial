{
  name: "Legendarium",
  num: -493171,
  accuracy: true,
  basePower: 0,
  category: "Status",
  pp: 10,
  priority: 0,
  flags: { failencore: 1, failmefirst: 1, nosleeptalk: 1, nocopycat: 1 },
  ignoreImmunity: true,
  invocations: [
      "spacialrend", "sacredfire", "sunsteelstrike", "moongeistbeam", "surgingstrikes",
      "thundercage", "seedflare", "thousandarrows", "oblivionwing", "collisioncourse", "malignantchain"
  ],
  onHit(target, source, move) {
    const trial = source.species.id === "arceusgospeltrial";
    const id = trial ? source.empyreanInvocation : this.sample(move.invocations);
    if (!id) return false;
    if (trial) {
      source.empyreanInvocation = null;
      source.empyreanLastInvocation = id;
      this.add("-empyreaninvoke", source, id, target);
    }
    const called = this.dex.getActiveMove(id);
    called.target = "normal";
    return this.actions.useMove(called, source, target, { ...move, ignoreAbility: called.ignoreAbility });
  },
  target: "normal",
  type: "Normal"
}
