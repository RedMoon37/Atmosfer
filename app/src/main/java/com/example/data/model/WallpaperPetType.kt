package com.example.data.model

enum class PetMovement {
  WALK,
  HOP,
  FLY,
}

enum class WallpaperPetType(
  val id: String,
  val labelTr: String,
  val movement: PetMovement,
) {
  NONE("none", "Yok", PetMovement.WALK),
  CAT("cat", "Kedi", PetMovement.WALK),
  DOG("dog", "Köpek", PetMovement.WALK),
  RABBIT("rabbit", "Tavşan", PetMovement.HOP),
  FOX("fox", "Tilki", PetMovement.WALK),
  PANDA("panda", "Panda", PetMovement.WALK),
  BEAR("bear", "Ayı", PetMovement.WALK),
  PENGUIN("penguin", "Penguen", PetMovement.WALK),
  DUCK("duck", "Ördek", PetMovement.WALK),
  OWL("owl", "Baykuş", PetMovement.FLY),
  BIRD("bird", "Kuş", PetMovement.FLY),
  BUTTERFLY("butterfly", "Kelebek", PetMovement.FLY),
  BEE("bee", "Arı", PetMovement.FLY),
  TURTLE("turtle", "Kaplumbağa", PetMovement.WALK),
  FROG("frog", "Kurbağa", PetMovement.HOP),
  HAMSTER("hamster", "Hamster", PetMovement.WALK),
  DEER("deer", "Geyik", PetMovement.WALK);

  companion object {
    fun fromId(id: String?): WallpaperPetType =
      entries.firstOrNull { it.id == id } ?: NONE
  }
}
