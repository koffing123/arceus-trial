{
  name: "Gospel Ascension",
  num: 2000493,
  gen: 9,
  rating: 5,
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1 },
  onStart(pokemon) {
    pokemon.addVolatile("trialward");
  },
  onDisableMove(pokemon) {
    if (pokemon.species.id !== "arceusgospeltrial") return;
    const invoked = Boolean(pokemon.empyreanInvocation);
    for (const slot of pokemon.moveSlots) {
      if ((slot.id === "legendarium") !== invoked) pokemon.disableMove(slot.id);
    }
  },
  onResidualOrder: 25,
  onResidual(pokemon) {
    if (pokemon.species.id === "arceusgospeltrial" && pokemon.hp) {
      if (!pokemon.empyreanCouncilOpened && pokemon.hp <= pokemon.maxhp * .65 && pokemon.hp > pokemon.maxhp * .30) {
        pokemon.empyreanCouncilOpened = true;
        pokemon.empyreanSeals = new Set(["power", "wisdom", "life"]);
        this.add("-empyreanseal", pokemon, "raised");
      }
      if (pokemon.empyreanSeals?.size && pokemon.hp <= pokemon.maxhp * .30) {
        pokemon.empyreanSeals.clear();
        this.add("-empyreanseal", pokemon, "expired");
      }
      if (pokemon.empyreanSeals?.has("life"))
        this.heal(Math.max(1, Math.floor(pokemon.maxhp / 32)), pokemon, pokemon, this.effect);
    }
    if (pokemon.empyreanInvocation && pokemon.empyreanInvocationTurn <= this.turn)
      pokemon.empyreanInvocation = null;
    const encore = pokemon.moveSlots?.[0]?.id === "ringbreakedict";
    if (pokemon.species.id !== "arceusgospeltrial" || !pokemon.hp || this.turn % (encore ? 2 : 3) !== 1 ||
        pokemon.empyreanInvocation || !(pokemon.getMoveData("legendarium")?.pp > 0)) return;
    const legend = this.dex.moves.get("legendarium");
    if (!Array.isArray(legend.invocations)) return;
    let pool = legend.invocations.filter(id => id !== pokemon.empyreanLastInvocation);
    if (encore) {
      const seen = pokemon.encoreSeen ??= new Set();
      if (pool.every(id => seen.has(id))) seen.clear();
      pool = pool.filter(id => !seen.has(id));
    }
    const chosen = this.sample(pool);
    if (encore) pokemon.encoreSeen.add(chosen);
    pokemon.empyreanInvocation = chosen;
    pokemon.empyreanInvocationTurn = this.turn + 1;
    this.add("-empyreaninvocation", pokemon, chosen);
  },
  onDamage(damage, target, source, effect) {
    if (effect.effectType !== "Move") {
      if (effect.effectType === "Ability") this.add("-activate", source, "ability: " + effect.name);
      return false;
    }
  },
  onSourceModifyDamage(damage, source, target, move) {
    if (target.species.id === "arceusgospeltrial" && target.empyreanSeals?.has("wisdom"))
      return this.chainModify(.80);
  },
  onDamagingHit(damage, target, source, move) {
    if (target.species.id === "arceusgospeltrial" && damage > 0 && target.hp &&
        source.side !== target.side && target.empyreanSeals?.size && target.empyreanLastSealMove !== move) {
      const seals = target.empyreanSeals;
      const threshold = Math.ceil(target.maxhp / 20);
      let broken;
      if (damage >= threshold && move.category === "Physical" && seals.has("power")) broken = "power";
      else if (damage >= threshold && move.category === "Special" && seals.has("wisdom")) broken = "wisdom";
      else if (target.getMoveHitData(move).typeMod > 0 && seals.has("life")) broken = "life";
      if (broken) {
        seals.delete(broken);
        target.empyreanLastSealMove = move;
        this.add("-empyreanseal", target, broken);
      }
    }
    if (damage <= 0 || !target.hp || source === target || target.gospelResonanceSpent) return;
    if (target.getMoveHitData(move).typeMod <= 0) return;
    target.gospelResonanceSpent = true;
    target.gospelResonance = true;
    this.add("-activate", target, "ability: Gospel Ascension");
  },
  onModifyMove(move, pokemon) {
    if (!pokemon.gospelResonance || move.category === "Status") return;
    pokemon.gospelResonance = false;
    move.gospelEmpowered = true;
  },
  onBasePower(basePower, pokemon, target, move) {
    const empowered = move.gospelEmpowered ? 1.25 : 1;
    const sealed = pokemon.species.id === "arceusgospeltrial" && pokemon.empyreanSeals?.has("power") ? 1.2 : 1;
    if (empowered !== 1 || sealed !== 1) return this.chainModify(empowered * sealed);
  },
  onBeforeFaint(pokemon) {
    const form = pokemon.species.id;
    if (form !== "arceusgospel" || pokemon.baseSpecies.id !== form || pokemon.transformed || pokemon.gospelAscended) return;
    const nextForm = "Arceus-Origin";
    if (!this.dex.species.get(nextForm).exists) return;
    const pending = this.log.length;
    pokemon.hp = 1;
    const survived = pokemon.getHealth();
    pokemon.faintQueued = false;
    this.add("-gospelascension", pokemon);
    if (!pokemon.formeChange(nextForm, this.effect, true)) {
      this.log.splice(pending, 1);
      pokemon.hp = 0;
      pokemon.faintQueued = true;
      return;
    }
    pokemon.gospelAscended = true;
    const zeroHealth = `|-damage|${pokemon}|0 fnt`;
    const damage = `|-damage|${pokemon}|`;
    for (let i = this.sentLogPos; i < pending; i++) {
      const line = this.log[i];
      if (line !== zeroHealth && !line.startsWith(zeroHealth + "|")) continue;
      const isPrivate = this.log[i - 1] === "|split|" + survived.side;
      this.log[i] = damage + (isPrivate ? survived.secret : survived.shared) + line.slice(zeroHealth.length);
    }
    pokemon.hp = pokemon.maxhp;
    this.add("-heal", pokemon, pokemon.getHealth, "[silent]");
    const swap = this.dex.conditions.get("gospelascension");
    if (!pokemon.addVolatile(swap, pokemon)) {
      swap.onEnd.call(this, pokemon);
    } else if (!this.queue.willMove(pokemon)) {
      pokemon.removeVolatile(swap);
    }
    return false;
  },
  condition: {
    noCopy: true,
    onAfterMove(pokemon) {
      pokemon.removeVolatile("gospelascension");
    },
    onResidualOrder: 99,
    onResidual(pokemon) {
      pokemon.removeVolatile("gospelascension");
    },
    onSwitchOut(pokemon) {
      pokemon.removeVolatile("gospelascension");
    },
    onEnd(pokemon) {
      if (pokemon.gospelOriginLoadout || !(pokemon.species.id === "arceusorigin" || pokemon.species.id === "arceusorigintrial") || !pokemon.hp) return;
      const originMoves = ["paleverdict", "firmamentfall", "worldlinesever", "stillpoint"];
      const gospelPp = pokemon.baseMoveSlots.map(slot => slot.id + ":" + slot.pp).join(",");
      pokemon.baseMoveSlots = originMoves.map(id => {
        const move = this.dex.moves.get(id);
        return {
          move: move.name, id: move.id, pp: move.pp, maxpp: move.pp,
          target: move.target, disabled: false, disabledSource: "", used: false
        };
      });
      pokemon.moveSlots = pokemon.baseMoveSlots.slice();
      pokemon.gospelOriginLoadout = true;
      this.add("-gospeloriginmoves", pokemon.uuid, originMoves.join(","), gospelPp);
    }
  }
}
