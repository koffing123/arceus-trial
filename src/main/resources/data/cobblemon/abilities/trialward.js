{

  name: "Trial Ward",
  num: 2000510,
  gen: 9,
  rating: 0,
  isNonstandard: "Custom",
  flags: { cantsuppress: 1, notrace: 1, failroleplay: 1, noreceiver: 1, noentrain: 1, failskillswap: 1, notransform: 1 },
  condition: {
    noCopy: true,
    onStart(pokemon) {
      this.effectState.wardTurn = this.turn;
      this.effectState.next = this.turn + (pokemon.empyreanTransitioning || !this.turn ? 1 : 0);
    },

    onFoeTryMovePriority: 100,
    onFoeTryMove(user, target, move) {
      const boss = this.effectState.target;
      if (!boss || !boss.hp || move.trialCountered || user.side === boss.side) return;
      const W = this.dex.conditions.getByID("trialward");
      const at = !target || target === boss || move.target === "all" || move.target === "self" ||
        move.target === "allAdjacentFoes" || move.target === "foeSide" || move.target === "allySide" ||
        move.target === "allAdjacent";
      if (!at) return;
      const kind = W.kindOf(move);
      if (!kind) return;
      if (kind === "percent") return;
      move.trialCountered = true;

      W.answer.call(this, boss, user, kind, move);
      return null;
    },

    onTryAddVolatile(status, target, source, effect) {
      if (!source || source.side === target.side) return;
      const W = this.dex.conditions.getByID("trialward");
      const kind = W.VOLATILE[status.id];
      if (!kind) return;
      if (!(effect && effect.trialCountered)) W.announce.call(this, target, source, kind, effect);
      return null;
    },
    onSetAbility(ability, target, source, effect) {
      if (source && source.side !== target.side) return false;
    },
    onTakeItem(item, pokemon, source) {
      if (source && source.side !== pokemon.side) return false;
    },
    onDamagePriority: -101,
    onDamage(damage, target, source, effect) {
      if (!effect || effect.effectType !== "Move" || !source || source.side === target.side) return;
      const W = this.dex.conditions.getByID("trialward");
      if (W.kindOf(effect) !== "percent") {
        const form = target.species.id;
        const plate = ["arceusnormalchallenge", "arceusflamechallenge", "arceustidechallenge", "arceusverdantchallenge"].includes(form);
        if (!plate && form !== "arceusgospeltrial" && form !== "arceusorigintrial") return;
        const limit = Math.ceil(target.maxhp * (plate ? .52 : .32));
        if (damage > limit) return limit + Math.floor((damage - limit) * .12);
        return;
      }
      const cap = Math.max(1, Math.floor(target.maxhp / 16));
      if (damage <= cap) return;
      W.announce.call(this, target, source, "percent", effect);
      return cap;
    },

    onUpdate(boss) {
      const W = this.dex.conditions.getByID("trialward");
      for (const foe of boss.foes()) {
        if (foe.transformed && !foe.m.trialBidoof && foe.species.baseSpecies === boss.species.baseSpecies) {
          W.bidoof.call(this, boss, foe, true);
          W.announce.call(this, boss, foe, "transform", null);
        }
      }
      W.report.call(this, boss, this.effectState);
    },
    onFoeSwitchIn(pokemon) {
      const boss = this.effectState.target;
      delete pokemon.m.trialSplash;
      if (pokemon.m.trialBidoof) {
        const W = this.dex.conditions.getByID("trialward");
        W.bidoof.call(this, boss, pokemon, false);
        this.add("-trialcounter", boss, "bidoof", pokemon);
      }
    },
    onResidualOrder: 22,
    onResidual(boss) {
      const W = this.dex.conditions.getByID("trialward");

      for (const foe of boss.foes()) {
        const lock = foe.m.trialSplash;
        if (lock && this.turn >= lock.until) {
          if (foe.isActive) foe.moveSlots = lock.saved;
          delete foe.m.trialSplash;
          this.add("-trialcounter", boss, "unlock", foe);
        }
      }

      if (W.thirsty(boss)) W.refill.call(this, boss, null);
      this.effectState.next = this.turn + 1;
    },

    OHKO: { fissure: "fissure", sheercold: "sheercold", guillotine: "guillotine", horndrill: "horndrill" },
    ABILITY: ["skillswap", "roleplay", "entrainment", "simplebeam", "worryseed", "gastroacid", "doodle"],
    FEAR: ["endeavor", "finalgambit"],
    PERCENT: ["superfang", "ruination", "naturesmadness", "guardianofalola"],
    LOCK: ["encore", "disable", "torment", "imprison", "taunt"],
    ITEM: ["trick", "switcheroo", "bestow"],
    PP: ["spite", "grudge"],
    VOLATILE: { perishsong: "perish", destinybond: "destiny", gastroacid: "ability", encore: "lock", disable: "lock",
      torment: "lock", taunt: "lock", imprison: "lock" },

    kindOf(move) {
      const id = move.id;
      if (id === "perishsong") return "perish";
      if (id === "destinybond") return "destiny";
      if (this.OHKO[id] || move.ohko) return "ohko";
      if (id === "painsplit") return "painsplit";
      if (this.ABILITY.includes(id)) return "ability";
      if (this.FEAR.includes(id)) return "fear";
      if (this.PERCENT.includes(id)) return "percent";
      if (this.LOCK.includes(id)) return "lock";
      if (this.ITEM.includes(id)) return "item";
      if (id === "transform") return "transform";
      if (this.PP.includes(id)) return "pp";
      return null;
    },

    report(boss, own) {
      if (!boss.hp) return;
      const W = this.dex.conditions.getByID("trialward");
      const now = W.chips.call(this, boss, Math.max(own.next || 0, this.turn)).map(c => c.join(":")).join(",");
      if (now === own.shown) return;
      own.shown = now;
      this.add("-trialstate", boss, now || "none");
    },
    chips(boss, next) {
      const s = boss.abilityState, out = [];
      const put = (id, count, detail) => out.push([id, count === undefined ? "" : count, detail || ""]);
      const kind = type => String(type || "").toLowerCase();

      const announce = next + (4 - next % 3) % 3;
      const turn = Math.max(1, next - (s.firstTurn || 1) + 1);
      switch (boss.species.id) {
        case "arceusnormalchallenge":
          if (!s.broken) put("adapt", undefined, kind(s.attunedType));
          break;
        case "arceusflamechallenge":
          if (s.suns !== 0) put("heat", Math.min(4, Math.floor((turn - 1) / 2)));
          if (s.suns !== 0) put("flame", 3 - (turn - 1) % 3);
          break;
        case "arceustidechallenge":
          put(["calm", "undertow", "hightide"][Math.floor((turn - 1) / 2) % 3], 2 - (turn - 1) % 2);
          break;
        case "arceusverdantchallenge": {
          const age = s.seedTurn >= 0 ? next - s.seedTurn : 0;
          if (age > 2) put("sprout", Math.max(1, 5 - age));
          else if (age > 0) put("seed", 3 - age);
          else put("root", 3 - (turn - 1) % 3);
          if (boss.status) put("cleanse", Math.max(1, 3 - (s.statusTurns || 0)));
          break;
        }
        case "arceusgospeltrial":
          if (boss.empyreanInvocation) put("legend", 1, boss.empyreanInvocation);
          else put("legend", boss.moveSlots?.[0]?.id === "ringbreakedict" ? (next % 2 ? 2 : 3) : announce + 2 - next);
          if (boss.empyreanSeals?.size) for (const seal of ["power", "wisdom", "life"])
            put(seal, undefined, boss.empyreanSeals.has(seal) ? "" : "broken");
          if (boss.gospelResonance) put("resonance");
          break;
        case "arceusorigintrial":
          if (!s.origin) break;
          if (s.phase === 2) put("unmaking", Math.max(1, s.deadline - next + 1));
          else if (s.wheel >= 0) put(["zenith", "inferno", "deluge", "verdure"][s.wheel]);
          if (s.staggerUntil >= next) put("stagger", s.staggerUntil - next + 1);
          if (s.mark?.hp) put("mark", 1);
          if (s.heavenfall >= next) put("heavenfall", s.heavenfall - next + 1);
          put("repeat", undefined, kind(s.attunedType));
          break;
        default:
          if (boss.ability !== "solardominion" || s.phase === undefined) break;
          if (s.open) { put("open"); break; }
          if (s.phase === 2) {
            if (s.due >= next) put("collapse", s.due - next + 1, s.hit || s.ward ? "half" : "");
            put("sun");
          } else {
            const due = s.due >= next;
            put("verdict", due ? s.due - next + 1 : announce + 2 - next, due ? (s.slot ? "second" : "first") : "");
            if (s.phase === 1) {
              if (s.exposed >= next) put("exposed", s.exposed - next + 1);
              else put("shield");
            }
          }
          put("halo");
      }
      return out;
    },

    announce(boss, user, kind, move) {
      const detail = move && this.dex.conditions.getByID("trialward").OHKO[move.id] || "";
      this.add("-trialcounter", boss, kind, user || "", detail);
    },
    answer(boss, user, kind, move) {
      const W = this.dex.conditions.getByID("trialward");
      W.announce.call(this, boss, user, kind, move);
      switch (kind) {
        case "perish":
          user.addVolatile("yawn", boss);
          break;
        case "destiny":
          break;
        case "ohko":
          if (move.id === "horndrill") user.addVolatile("confusion", boss);
          break;
        case "painsplit": {
          const half = Math.floor(user.hp / 2);
          if (half > 0) this.directDamage(half, user, boss);
          break;
        }
        case "ability":
          if (user.ability !== "truant") {
            const old = user.setAbility("truant", boss, true);
            if (old !== false) this.add("-ability", user, "Truant", "[from] ability: Trial Ward");
          }
          break;
        case "fear":
          if (this.canSwitch(user.side)) this.actions.dragIn(user.side, user.position);
          break;
        case "lock":
          W.splash.call(this, user);
          break;
        case "item": {
          const bonk = Math.min(user.hp - 1, Math.max(1, Math.floor(user.maxhp / 16)));
          if (bonk > 0) this.directDamage(bonk, user, boss);
          break;
        }
        case "transform":
          W.bidoof.call(this, boss, user, true);
          break;
        case "pp":
          W.refill.call(this, boss, user);
          break;
      }
    },
    slot(pokemon, id) {
      const known = pokemon.baseMoveSlots.find(s => s.id === id);
      if (known) return known;
      const move = this.dex.moves.get(id);
      return { move: move.name, id: move.id, pp: move.pp, maxpp: move.pp, target: move.target,
        disabled: false, disabledSource: "", used: false, virtual: true };
    },
    splash(user) {
      const W = this.dex.conditions.getByID("trialward");
      if (!user.m.trialSplash) user.m.trialSplash = { saved: user.moveSlots };
      user.m.trialSplash.until = this.turn + 2;
      user.moveSlots = [W.slot.call(this, user, "splash")];
    },
    bidoof(boss, user, loud) {
      const W = this.dex.conditions.getByID("trialward");
      const species = this.dex.species.get("bidoof");
      if (!species.exists) return false;
      user.transformed = false;
      user.setSpecies(species, this.effect);
      user.setAbility("simple", boss, true);
      user.clearBoosts();
      if (loud) this.add("-clearboost", user, "[silent]");
      delete user.m.trialSplash;
      user.moveSlots = [W.slot.call(this, user, "splash"), W.slot.call(this, user, "tackle")];
      user.m.trialBidoof = true;
      return true;
    },
    thirsty(boss) {
      return boss.moveSlots.some(s => !s.virtual && s.maxpp > 0 && s.pp <= Math.ceil(s.maxpp / 4));
    },
    refill(boss, user) {
      for (const s of boss.moveSlots) s.pp = s.maxpp;
      for (const s of boss.baseMoveSlots) s.pp = s.maxpp;
      if (!user) this.add("-trialcounter", boss, "pp", "");
    },
  },
}
