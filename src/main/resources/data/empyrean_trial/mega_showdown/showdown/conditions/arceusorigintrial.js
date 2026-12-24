{
  name: "Origin Arena Slot",
  onStart(pokemon) {
    if (this.gameType === "doubles" && pokemon.species.id === "arceusorigintrial" &&
        pokemon.side.pokemon.length === 1 && pokemon.side.active.length === 2 &&
        pokemon.side.active[0] === pokemon && !pokemon.side.active[1]) {
      pokemon.side.active.length = 1;
      pokemon.side.slotConditions.length = 1;
    }
  }
}
