{
  name: "Origin Principle",
  num: 2000496,
  gen: 9,
  rating: 4,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  onBeforeSwitchIn(pokemon) {
    const side = pokemon.side;
    if (this.gameType === "doubles" && pokemon.species.id === "arceusorigintrial" &&
        side.pokemon.length === 1 && side.active[0] === pokemon && side.active.length === 2 &&
        !side.active[1]) {
      side.active.length = 1;
      side.slotConditions.length = 1;
    }
  },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    this.effectState.attunedType = null;
    this.effectState.attack = null;
    this.effectState.repeating = false;
    this.effectState.announced = false;
    if (pokemon.species.id !== "arceusorigintrial") return;
    const state = this.effectState;
    state.origin = true;
    state.phase = 0;
    state.phaseTurn = -1;
    state.wheel = -1;
    state.first = null;
    state.comboTurn = -1;
    state.staggerUntil = -1;
    state.columns = 0;
    state.mark = null;
    state.deadline = 0;
    state.delayUsed = false;
    state.heavenfall = 0;
    state.warded = new Set();
  },
  onSourceModifyDamage(damage, source, target, move) {
    if (source === target || move.category === "Status") return;
    const state = this.effectState;
    if (state.attack !== move) {
      state.attack = move;
      state.repeating = state.attunedType === move.type;
      state.announced = false;
    }
    if (state.origin && this.turn <= state.staggerUntil) return this.chainModify([5120, 4096]);
    if (state.repeating) return this.chainModify([2662, 4096]);
    if (state.origin && state.phase === 0) return this.chainModify([3277, 4096]);
  },
  onDamage(damage, target) {
    const state = this.effectState;
    if (!state.origin || state.phase === 2) return;
    const floor = Math.ceil(target.maxhp * (state.phase === 0 ? 0.5 : 0.2));
    return Math.min(damage, Math.max(0, target.hp - floor));
  },
  onTryHeal(damage, target) {
    if (this.effectState.origin && this.effectState.phase === 2 && target === this.effectState.target) return false;
  },
  onDamagingHit(damage, target, source, move) {
    if (damage <= 0 || source === target || !target.hp) return;
    const state = this.effectState;
    state.attunedType = move.type;
    if (state.repeating && !state.announced) {
      state.announced = true;
      this.add("-activate", target, "ability: Origin Principle");
    }
    if (!state.origin || source.side === target.side) return;
    if (state.comboTurn !== this.turn) {
      state.comboTurn = this.turn;
      state.first = { pokemon: source, type: move.type };
    } else if (this.turn > state.staggerUntil && state.first.pokemon !== source && state.first.type !== move.type) {
      state.staggerUntil = this.turn + 1;
      if (state.phase < 2) state.columns = Math.min(3, state.columns + 1);
      if (state.phase === 2 && !state.delayUsed) {
        state.deadline++;
        state.delayUsed = true;
      }
      this.add("-originfinale", target, "stagger", state.columns);
    }
  },
  onModifyAtk(atk, pokemon) {
    if (this.effectState.origin && this.turn <= this.effectState.staggerUntil) return this.chainModify([3072, 4096]);
    if (this.effectState.origin && this.effectState.wheel === 1) return this.chainModify([5120, 4096]);
  },
  onModifySpA(spa, pokemon) {
    if (this.effectState.origin && this.turn <= this.effectState.staggerUntil) return this.chainModify([3072, 4096]);
    if (this.effectState.origin && this.effectState.wheel === 2) return this.chainModify([5120, 4096]);
  },
  onAnyAfterMove(source) {
    if (this.effectState.origin && source.side !== this.effectState.target.side &&
        (source.volatiles.protect || source.volatiles.detect))
      this.effectState.warded.add(source);
  },
  onResidualOrder: 23,
  onResidual(pokemon) {
    const state = this.effectState;
    if (!state.origin || !pokemon.hp) return;
    const warded = state.warded;
    state.warded = new Set();
    const foes = pokemon.foes().filter(p => p.hp);
    if (state.heavenfall === this.turn) {
      state.heavenfall = 0;
      if (this.turn <= state.staggerUntil) this.add("-originfinale", pokemon, "ritecancel");
      else {
        this.add("-originfinale", pokemon, "riteimpact");
        for (const foe of foes) if (!warded.has(foe))
          this.damage(Math.max(1, Math.floor(foe.maxhp * (20 - 3 * state.columns) / 100)), foe, pokemon, this.effect);
      }
    }
    if (state.phase < 2 && pokemon.hp <= Math.ceil(pokemon.maxhp * (state.phase === 0 ? 0.5 : 0.2))) {
      state.phase++;
      state.phaseTurn = this.turn;
      state.mark = null;
      if (state.phase === 1) {
        this.add("-originfinale", pokemon, "convergence");
        this.boost({ spe: 1 }, pokemon, pokemon, this.effect);
      } else {
        state.deadline = this.turn + (state.columns >= 1 ? 6 : 5);
        state.wheel = -1;
        this.add("-originfinale", pokemon, "unmaking", state.deadline - this.turn);
      }
      return;
    }
    if (state.phase === 2) {
      const left = state.deadline - this.turn;
      if (left > 0) {
        this.add("-originfinale", pokemon, "countdown", left);
        for (const foe of foes) this.damage(Math.max(1, Math.floor(foe.maxhp / 16)), foe, pokemon, this.effect);
      } else {
        this.add("-originfinale", pokemon, "collapse");
        for (const foe of foes) this.damage(Math.max(1, Math.floor(foe.maxhp * (75 - 10 * state.columns) / 100)), foe, pokemon, this.effect);
        state.deadline = this.turn + 2;
      }
      return;
    }
    if (state.mark) {
      if (foes.includes(state.mark) && this.turn > state.staggerUntil) {
        if (state.columns >= 2 && !state.bent) {
          state.bent = true;
          this.add("-originfinale", pokemon, "refract");
        } else {
          this.add("-originfinale", pokemon, "strike", state.mark.name);
          this.damage(Math.max(1, Math.floor(state.mark.maxhp / 4)), state.mark, pokemon, this.effect);
        }
      }
      state.mark = null;
    }
    if (this.turn % 2 === 1) {
      state.wheel = (state.wheel + 1) % 4;
      this.add("-originfinale", pokemon, ["zenith", "inferno", "deluge", "verdure"][state.wheel]);
      if (state.wheel === 3 && this.turn > state.staggerUntil)
        this.heal(Math.floor(pokemon.maxhp / 16), pokemon, pokemon, this.effect);
    } else if (state.phase === 1 && foes.length) {
      state.mark = this.sample(foes);
      this.add("-originfinale", pokemon, "mark", state.mark.name);
    }
    if ((this.turn - 3) % 4 === 0) {
      state.heavenfall = this.turn + 1;
      this.add("-originfinale", pokemon, "heavenfall");
    }
  }
}
