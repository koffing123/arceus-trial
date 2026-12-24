{
  name: "Worldline Sever",
  num: -493183,
  accuracy: 100,
  basePower: 84,
  category: "Physical",
  pp: 10,
  priority: 0,
  flags: { protect: 1, mirror: 1 },
  onBasePower(basePower, source, target) {
    if (target.getStat("spe") > source.getStat("spe")) {
      return this.chainModify([5734, 4096]);
    }
  },
  target: "normal",
  type: "Fighting"
}
