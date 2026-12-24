{
  name: "Abyssal Pressure",
  num: 2000511,
  gen: 9,
  rating: 5,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  onBeforeFaint(pokemon) {
    return this.dex.abilities.get("empyreanplates").onBeforeFaint.call(this, pokemon);
  },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    if (pokemon.species.id !== "arceustidechallenge") return;
    this.effectState.firstTurn = Math.max(1, this.turn + (pokemon.empyreanTransitioning ? 1 : 0));
    this.field.clearWeather();
    this.field.setWeather("primordialsea", pokemon);
    this.add("-empyreanmechanic", pokemon, "tide", 0);
  },
  onEnd(pokemon) {
    if (this.field.weatherState.source === pokemon && this.field.weather === "primordialsea") this.field.clearWeather();
  },
  onAnyDeductPP(target, source, move) {
    const boss = this.effectState.target;
    const turn = this.turn - this.effectState.firstTurn + 1;
    const undertow = turn >= 1 && Math.floor((turn - 1) / 2) % 3 === 1;
    if (undertow && boss.species.id === "arceustidechallenge" && source && !source.isAlly(boss) &&
        (target === boss || (target === source && !move.flags.mustpressure && ["self", "allies", "allySide", "allyTeam"].includes(move.target)))) return 2;
  },
  onAnyTryMovePriority: 2,
  onAnyTryMove(attacker, defender, move) {
    if (this.effectState.target.species.id === "arceustidechallenge" &&
        this.field.effectiveWeather() === "primordialsea" && move.type === "Fire" && move.category !== "Status") {
      this.add("-fail", attacker, "primordialsea");
      this.attrLastMove("[still]");
      return null;
    }
    const boss = this.effectState.target;
    const turn = this.turn - this.effectState.firstTurn + 1;
    const undertow = turn >= 1 && Math.floor((turn - 1) / 2) % 3 === 1;
    if (undertow && boss.species.id === "arceustidechallenge" && !attacker.isAlly(boss) &&
        move.target === "foeSide" && !move.flags.mustpressure) attacker.deductPP(move, 2);
  },
  onBasePower(basePower, source, target, move) {
    const turn = this.turn - this.effectState.firstTurn + 1;
    if (turn >= 1 && Math.floor((turn - 1) / 2) % 3 === 2 && move.type === "Water")
      return this.chainModify([4915, 4096]);
  },
  onFoeModifySpe(spe, foe) {
    const turn = this.turn - this.effectState.firstTurn + 1;
    if (turn >= 1 && Math.floor((turn - 1) / 2) % 3 === 1 && !foe.hasType("Water") && !foe.hasType("Flying"))
      return this.chainModify(0.67);
  },
  onAnyAfterMove(source, target, move) {
    if (move.id === "protect" && source.volatiles?.protect) {
      this.effectState.guarded = source;
      this.effectState.guardTurn = this.turn;
    }
  },
  onResidualOrder: 24,
  onResidual(pokemon) {
    if (pokemon.species.id !== "arceustidechallenge") return;
    const turn = this.turn - this.effectState.firstTurn + 1;
    if (turn > 0 && turn % 2 === 0) this.add("-empyreanmechanic", pokemon, "tide", (turn / 2) % 3);
    if (turn >= 1 && Math.floor((turn - 1) / 2) % 3 === 2) {
      for (const foe of pokemon.foes()) {
        const safe = foe.hasType("Water") || foe.hasType("Flying") ||
          (this.effectState.guardTurn === this.turn && this.effectState.guarded === foe);
        if (!this.effectState.sheltered && safe) {
          this.effectState.sheltered = true;
          this.add("-empyreanmechanic", pokemon, "boon", 2);
        }
        if (!safe) this.damage(foe.baseMaxhp / 8, foe, pokemon, this.effect);
      }
    }
  }
}
