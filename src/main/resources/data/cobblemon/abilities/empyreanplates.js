{
  name: "Empyrean Plates",
  num: 2000494,
  gen: 9,
  rating: 5,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1 },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
    if (pokemon.species.id === "arceusnormalchallenge") {
      this.add("-empyreanmechanic", pokemon, "adapt", 0);
      if (pokemon.moves?.includes("swordsdance") && !pokemon.trialOrder) {
        pokemon.trialOrder = this.sample(["fgt", "tfg", "tgf", "gft", "gtf"]).split("");
      }
    }
  },
  onSourceModifyDamage(damage, source, target, move) {
    if (target.species.id !== "arceusnormalchallenge" || source === target || move.category === "Status") return;
    const state = this.effectState;
    if (state.attack !== move) {
      state.attack = move;
      state.repeating = state.attunedType === move.type;
      state.announced = false;
    }
    if (!state.broken && state.repeating) return this.chainModify([3277, 4096]);
  },
  onDamagingHit(damage, target, source, move) {
    if (target.species.id !== "arceusnormalchallenge" || damage <= 0 || source === target || !target.hp) return;
    const state = this.effectState;
    if (!state.broken && state.attunedType && state.attunedType !== move.type) {
      state.broken = true;
      this.add("-empyreanmechanic", target, "boon", 0);
    }
    state.attunedType = move.type;
    if (!state.broken && state.repeating && !state.announced) {
      state.announced = true;
      this.add("-activate", target, "ability: Empyrean Plates");
    }
  },
  onBeforeFaint(pokemon) {
    const form = pokemon.species.id;
    const nextPhase = pokemon.trialOrder ? {
      f: ["Arceus-Flame Challenge", "fire"],
      t: ["Arceus-Tide Challenge", "water"],
      g: ["Arceus-Verdant Challenge", "grass"]
    }[pokemon.trialOrder[0]] : {
      arceusnormalchallenge: ["Arceus-Flame Challenge", "fire"],
      arceusflamechallenge: ["Arceus-Tide Challenge", "water"],
      arceustidechallenge: ["Arceus-Verdant Challenge", "grass"]
    }[form];
    if (!nextPhase || pokemon.baseSpecies.id !== form || pokemon.transformed) return;
    const [next, type] = nextPhase;
    if (!this.dex.species.get(next).exists) return;
    const pending = this.log.length;
    pokemon.hp = 1;
    const survived = pokemon.getHealth();
    pokemon.faintQueued = false;
    this.add("-empyreanplate", pokemon, type);
    pokemon.empyreanTransitioning = true;
    const changed = pokemon.formeChange(next, this.effect, true);
    pokemon.empyreanTransitioning = false;
    if (!changed) {
      this.log.splice(pending, 1);
      pokemon.hp = 0;
      pokemon.faintQueued = true;
      return;
    }
    if (pokemon.trialOrder) pokemon.trialOrder.shift();
    const zeroHealth = `|-damage|${pokemon}|0 fnt`;
    const damage = `|-damage|${pokemon}|`;
    for (let i = this.sentLogPos; i < pending; i++) {
      const line = this.log[i];
      if (line !== zeroHealth && !line.startsWith(zeroHealth + "|")) continue;
      const isPrivate = this.log[i - 1] === "|split|" + survived.side;
      this.log[i] = damage + (isPrivate ? survived.secret : survived.shared) + line.slice(zeroHealth.length);
    }
    for (const ally of pokemon.side.foe.pokemon) {
      if (!ally.hp || ally.fainted || ally.hp === ally.maxhp) continue;
      const healed = ally.heal(Math.floor(ally.maxhp * (ally.isActive ? 0.30 : 0.125)));
      if (!healed) continue;
      if (ally.isActive) this.add("-heal", ally, ally.getHealth, "[silent]");
      else this.add("-empyreanrestore", ally.uuid, ally.hp);
    }
    pokemon.hp = pokemon.maxhp;
    this.add("-heal", pokemon, pokemon.getHealth, "[silent]");
    this.queue.cancelMove(pokemon);
    const transition = this.dex.conditions.get("empyreanplates");
    if (!pokemon.addVolatile(transition, pokemon)) transition.onEnd.call(this, pokemon);
    else if (!this.queue.willMove(pokemon)) pokemon.removeVolatile(transition);
    return false;
  },
  condition: {
    realMove: "Empyrean Plates",
    noCopy: true,
    onAfterMove(pokemon) {
      pokemon.removeVolatile("empyreanplates");
    },
    onResidualOrder: 99,
    onResidual(pokemon) {
      pokemon.removeVolatile("empyreanplates");
    },
    onSwitchOut(pokemon) {
      pokemon.removeVolatile("empyreanplates");
    },
    onEnd(pokemon) {
      const form = pokemon.species.id;
      const phase = {
        arceusflamechallenge: ["fire", ["flamethrower", "earthpower", "solarbeam", "eruption"]],
        arceustidechallenge: ["water", ["surf", "icebeam", "thunder", "calmmind"]],
        arceusverdantchallenge: ["grass", ["energyball", "earthpower", "airslash", "gigadrain"]]
      }[form];
      if (!phase || !pokemon.hp || pokemon.empyreanMoveForm === form) return;
      const [type, moves] = phase;
      pokemon.baseMoveSlots = moves.map(id => {
        const move = this.dex.moves.get(id);
        return { move: move.name, id: move.id, pp: move.pp, maxpp: move.pp,
          target: move.target, disabled: false, disabledSource: "", used: false };
      });
      pokemon.moveSlots = pokemon.baseMoveSlots.slice();
      pokemon.empyreanMoveForm = form;
      this.add("-empyreanplatemoves", pokemon.uuid, type);
    }
  }
}
