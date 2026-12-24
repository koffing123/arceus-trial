{
  name: "Primordial Flame",
  num: 2000510,
  gen: 9,
  rating: 5,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  onBeforeFaint(pokemon) {
    return this.dex.abilities.get("empyreanplates").onBeforeFaint.call(this, pokemon);
  },
  onAnyTryMovePriority: 2,
  onAnyTryMove(attacker, defender, move) {
    if (this.effectState.target.species.id === "arceusflamechallenge" &&
        this.field.effectiveWeather() === "desolateland" && move.type === "Water" && move.category !== "Status") {
      this.add("-fail", attacker, "desolateland");
      this.attrLastMove("[still]");
      return null;
    }
  },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    if (pokemon.species.id !== "arceusflamechallenge") return;
    this.effectState.firstTurn = Math.max(1, this.turn + (pokemon.empyreanTransitioning ? 1 : 0));
    this.field.clearWeather();
    this.field.setWeather("desolateland", pokemon);
    this.add("-empyreanmechanic", pokemon, "heat", 0);
    this.effectState.exposure = {};
    this.effectState.suns = 3;
    this.effectState.lead = pokemon.foes()[0];
  },
  onEnd(pokemon) {
    if (this.field.weatherState.source === pokemon && this.field.weather === "desolateland") this.field.clearWeather();
  },
  onAnySetWeatherPriority: 2,
  onAnySetWeather(target, source, weather) {
    const boss = this.effectState.target;
    if (this.field.weather === "desolateland" && this.field.weatherState.source === boss &&
        weather.id !== "desolateland") return null;
  },
  onResidualOrder: 24,
  onResidual(pokemon) {
    if (pokemon.species.id !== "arceusflamechallenge") return;
    const turn = this.turn - this.effectState.firstTurn + 1;
    if (turn <= 0) return;
    const current = pokemon.foes()[0];
    const s = this.effectState;
    if (s.suns > 0 && current && ((s.lead && s.lead.hp && current !== s.lead) ||
        pokemon.status === "slp" || pokemon.volatiles?.flinch || pokemon.moveThisTurnResult === false)) {
      this.add("-empyreanmechanic", pokemon, "suns", --s.suns);
      if (!s.suns) this.add("-empyreanmechanic", pokemon, "boon", 1);
    }
    s.lead = current;
    if (turn % 3 === 0 && s.suns) this.boost({spa: 1}, pokemon);
    const intensity = Math.min(4, Math.floor((turn - 1) / 2));
    if (s.suns && (turn === 2 || turn === 4 || turn === 6 || turn === 8)) this.add("-empyreanmechanic", pokemon, "heat", intensity + 1);
    for (const foe of pokemon.foes()) {
      if (foe.hasType("Fire")) continue;
      const key = foe.uuid || foe.fullname;
      const turns = (this.effectState.exposure[key] || 0) + 1;
      this.effectState.exposure[key] = turns;
      if (turns >= 2 && !foe.status) foe.trySetStatus("brn", pokemon, this.effect);
      if (intensity && s.suns) this.damage(foe.baseMaxhp * [0, 1/32, 1/16, 3/32, 1/8][intensity], foe, pokemon, this.effect);
    }
  }
}
