# Crée le serveur de Fraudexa sur Azure. L'état est gardé dans Azure et verrouillé pendant chaque modification.
terraform {
  required_version = ">= 1.9"
  required_providers {
    azurerm = { source = "hashicorp/azurerm", version = "~> 4.0" }
  }
  backend "azurerm" {
    container_name = "etat"
    key            = "fraudexa.tfstate"
  }
}

provider "azurerm" {
  features {}
}

module "serveur" {
  source      = "./serveur"
  nom         = "fraudexa"
  region      = var.region
  taille      = var.taille
  cle_ssh     = var.cle_ssh
  mon_adresse = var.mon_adresse
}

output "adresse" {
  value = module.serveur.adresse
}
