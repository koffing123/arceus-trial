{
  name: "Solar Dominion",
  num: 2000497,
  gen: 9,
  rating: 4,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  onBeforeSwitchIn(pokemon) {
    const side = pokemon.side;
    if (this.gameType === "doubles" && side.pokemon.length === 1 && side.active.length === 2 && !side.active[1]) {
      side.active.length = 1;
      side.slotConditions.length = 1;
    }
  },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    Object.assign(this.effectState, {phase: 0, due: 0, slot: 0, hit: null, ward: null, exposed: 0, open: false});
    this.add("-solarfinale", pokemon, "opening");
  },
  onDamagePriority: -110,
  onDamage(damage, target, source, effect) {
    const s = this.effectState;
    if (s.open) return;
    const floor = s.phase === 2 ? 1 : Math.ceil(target.maxhp * (s.phase === 0 ? .65 : .24));
    let allowed = Math.min(damage, Math.max(0, target.hp - floor));
    if (allowed && source && source.side !== target.side && effect?.effectType === "Move") {
      if (s.guardTurn !== this.turn) {
        s.guardTurn = this.turn;
        s.halo = new Map();
      }
      const rate = s.phase !== 1 ? .105 : this.turn <= s.exposed ? .15 : .065;
      const budget = Math.max(1, Math.ceil(target.maxhp * rate));
      const spent = s.halo.get(source) || 0;
      allowed = Math.min(allowed, Math.max(0, budget - spent));
      s.halo.set(source, spent + allowed);
    }
    return allowed;
  },
  onSourceModifyDamage(damage, source, target, move) {
    const s = this.effectState;
    if (s.phase === 1 && this.turn > s.exposed && source !== target && move.category !== "Status") return this.chainModify(.60);
  },
  onDamagingHit(damage, target, source, move) {
    if (damage > 0 && this.effectState.due === this.turn && target.side !== source.side) {
      const s = this.effectState;
      if (!s.hit) {
        s.hit = source;
      } else if (s.hit !== source) {
        s.crossfire = true;
      }
    }
  },
  onAnyAfterMove(pokemon, target, move) {
    const s = this.effectState;
    if (pokemon.side === s.target.side || s.due !== this.turn || move.category !== "Status" ||
        pokemon.moveThisTurnResult === false) return;
    s.ward = pokemon;
  },
  onModifySpA(atk) {
    const s = this.effectState;
    if (s.phase === 2) return this.chainModify(1.20);
    if (s.phase === 1 && this.turn > s.exposed) return this.chainModify(1.10);
  },
  onTryHeal(damage, target) {
    if (target === this.effectState.target) return false;
  },
  onResidualOrder: 23,
  onResidual(pokemon) {
    const s = this.effectState;
    if (!pokemon.hp) return;
    if (s.due === this.turn) {
      const active = pokemon.side.foe.active;
      const marked = active[s.slot];
      const lone = active.filter(p => p && p.hp).length === 1;
      const interrupted = s.crossfire || (s.hit && s.ward && s.hit !== s.ward) || (lone && s.hit);

      if (s.phase === 2 && !s.open) {
        s.open = true;
        if (!interrupted) {
          this.add("-solarfinale", pokemon, "sunfire");
          this.actions.useMove("solarcollapse", pokemon, marked?.hp ? marked : active.find(p => p && p.hp));
        }
        this.add("-solarfinale", pokemon, interrupted ? "open" : "spent");
      } else if (s.phase === 1 && s.hit) {
        s.exposed = this.turn + 2;
        this.add("-solarfinale", pokemon, "shatter");
      } else if (marked && marked.hp) {
        this.add("-solarfinale", pokemon, "strike", s.slot);
        this.actions.useMove("solarverdict", pokemon, marked);
      } else {
        this.add("-solarfinale", pokemon, "clear");
      }
      s.due = 0;
    }
    if (s.phase === 0 && pokemon.hp <= Math.ceil(pokemon.maxhp * .65)) {
      s.phase = 1;
      this.add("-solarfinale", pokemon, "fragments");
    }
    if (s.phase === 1 && pokemon.hp <= Math.ceil(pokemon.maxhp * .24)) {
      s.phase = 2;
      this.add("-solarfinale", pokemon, "last");
    }
    if (s.open || (s.phase < 2 && this.turn % 3 !== 1)) return;
    const available = pokemon.side.foe.active.map((p,i) => p && p.hp ? i : -1).filter(i => i >= 0);
    if (!available.length) return;
    s.slot = available.find(i => i !== s.slot) ?? available[0];
    s.hit = s.ward = null;
    s.crossfire = false;
    s.due = this.turn + 1;
    this.add("-solarfinale", pokemon, s.phase === 2 ? "sun" : s.phase === 1 ? "split" : "mark", s.slot);
  }
}
