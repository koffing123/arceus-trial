{
  name: "Starweave Sanctuary",
  num: -493174,
  accuracy: true,
  basePower: 0,
  category: "Status",
  pp: 5,
  priority: 0,
  flags: { heal: 1, snatch: 1 },
  onTryHit(target) {
    const hazards = ["stealthrock", "spikes", "toxicspikes", "stickyweb", "gmaxsteelsurge"];
    if (target.hp >= target.maxhp && !hazards.some(id => target.side.sideConditions[id])) return false;
  },
  onHit(target) {
    this.heal(target.baseMaxhp / 3, target);
    const hazards = ["stealthrock", "spikes", "toxicspikes", "stickyweb", "gmaxsteelsurge"];
    for (const id of hazards) {
      if (target.side.removeSideCondition(id)) {
        this.add("-sideend", target.side, this.dex.conditions.get(id).name,
          "[from] move: Starweave Sanctuary", "[of] " + target);
      }
    }
  },
  target: "self",
  type: "Fairy"
}
