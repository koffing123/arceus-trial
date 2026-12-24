{
  name: "Eternal Life",
  num: 2000512,
  gen: 9,
  rating: 5,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  onBeforeFaint(pokemon) {
    if (pokemon.trialOrder?.length)
      return this.dex.abilities.get("empyreanplates").onBeforeFaint.call(this, pokemon);
  },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    if (pokemon.species.id !== "arceusverdantchallenge") return;
    if (this.field.weather === "primordialsea" || this.field.weather === "desolateland") this.field.clearWeather();
    this.field.setTerrain("eternallife", pokemon);
    this.add("-empyreanmechanic", pokemon, "forest", 0);
    this.effectState.firstTurn = Math.max(1, this.turn + (pokemon.empyreanTransitioning ? 1 : 0));
    this.effectState.statusTurns = 0;
    this.effectState.seedTurn = -1;
  },
  onEnd(pokemon) {
    if (this.field.terrainState.source === pokemon && this.field.terrain === "eternallife") this.field.clearTerrain();
  },
  onSourceModifyDamage(damage, source, target, move) {
    const planted = this.effectState.seedTurn;
    if (planted >= 0 && this.turn - planted > 2 && source && !source.isAlly(target) &&
        this.dex.getEffectiveness(move, target) <= 0) return this.chainModify(0.75);
  },
  onDamagingHit(damage, target, source, move) {
    if (this.effectState.seedTurn >= 0 && source && !source.isAlly(target) && this.dex.getEffectiveness(move, target) > 0) {
      this.effectState.seedTurn = -1;
      this.add("-empyreanmechanic", target, "forest", 3);
    }
  },
  onResidualOrder: 24,
  onResidual(pokemon) {
    if (pokemon.species.id !== "arceusverdantchallenge") return;
    const turn = this.turn - this.effectState.firstTurn + 1;
    if (turn <= 0) return;
    this.heal(pokemon.baseMaxhp / 16, pokemon, pokemon, this.effect);
    if (pokemon.status) {
      if (++this.effectState.statusTurns >= 3) {
        pokemon.cureStatus();
        this.effectState.statusTurns = 0;
      }
    } else {
      this.effectState.statusTurns = 0;
    }
    const planted = this.effectState.seedTurn;
    if (planted >= 0) {
      const age = this.turn - planted;
      if (age === 2) this.add("-empyreanmechanic", pokemon, "forest", 2);
      if (age >= 2) this.heal(pokemon.baseMaxhp / 16, pokemon, pokemon, this.effect);
      if (age >= 4) {
        this.effectState.seedTurn = -1;
        this.add("-empyreanmechanic", pokemon, "forest", 4);
      }
    }
    if (turn % 3 === 0 && this.effectState.seedTurn < 0) {
      this.effectState.seedTurn = this.turn;
      this.add("-empyreanmechanic", pokemon, "forest", 1);
    }
  },
  condition: {
    name: "Primordial Forest",
    realMove: "Eternal Life",
    effectType: "Terrain",
    duration: 0,
    onFieldStart() {
      this.add("-fieldstart", "Primordial Forest Terrain");
    },
    onFieldEnd() {
      this.add("-fieldend", "Primordial Forest Terrain");
    },
    onBasePowerPriority: 6,
    onBasePower(basePower, source, target, move) {
      if (move.type === "Grass" && source.isGrounded()) return this.chainModify([5325, 4096]);
    }
  }
}
