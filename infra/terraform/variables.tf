variable "region" {
  description = "Région Azure"
  default     = "francecentral"
}

variable "taille" {
  description = "Machine : 2 processeurs et 8 Go"
  default     = "Standard_B2as_v2"
}

variable "cle_ssh" {
  description = "Clé SSH publique de l'administrateur"
}

variable "mon_adresse" {
  description = "Seule adresse IP autorisée en SSH"
}
