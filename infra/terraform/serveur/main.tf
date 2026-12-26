# Module réutilisable : un réseau, un pare-feu et une machine Linux avec son disque.
variable "nom" {}
variable "region" {}
variable "taille" {}
variable "cle_ssh" {}
variable "mon_adresse" {}

resource "azurerm_resource_group" "g" {
  name     = var.nom
  location = var.region
}

# Réseau
resource "azurerm_virtual_network" "reseau" {
  name                = var.nom
  location            = var.region
  resource_group_name = azurerm_resource_group.g.name
  address_space       = ["10.0.0.0/16"]
}

resource "azurerm_subnet" "reseau" {
  name                 = var.nom
  resource_group_name  = azurerm_resource_group.g.name
  virtual_network_name = azurerm_virtual_network.reseau.name
  address_prefixes     = ["10.0.1.0/24"]
}

resource "azurerm_public_ip" "ip" {
  name                = var.nom
  location            = var.region
  resource_group_name = azurerm_resource_group.g.name
  allocation_method   = "Static"
}

# Pare-feu : le site pour tous, SSH pour une seule adresse.
# 6443 est l'entrée de Kubernetes pour GitHub Actions, dont l'adresse change : elle exige un jeton.
# Trivy signale ces ports ouverts à tous ; c'est voulu pour un site public.
#trivy:ignore:AZU-0047
resource "azurerm_network_security_group" "pare_feu" {
  name                = var.nom
  location            = var.region
  resource_group_name = azurerm_resource_group.g.name

  dynamic "security_rule" {
    for_each = {
      ssh        = { port = "22", source = var.mon_adresse, ordre = 100 }
      http       = { port = "80", source = "*", ordre = 110 }
      https      = { port = "443", source = "*", ordre = 120 }
      kubernetes = { port = "6443", source = "*", ordre = 130 }
    }
    content {
      name                       = security_rule.key
      priority                   = security_rule.value.ordre
      direction                  = "Inbound"
      access                     = "Allow"
      protocol                   = "Tcp"
      source_address_prefix      = security_rule.value.source
      source_port_range          = "*"
      destination_address_prefix = "*"
      destination_port_range     = security_rule.value.port
    }
  }
}

resource "azurerm_subnet_network_security_group_association" "pare_feu" {
  subnet_id                 = azurerm_subnet.reseau.id
  network_security_group_id = azurerm_network_security_group.pare_feu.id
}

# Machine et disque
resource "azurerm_network_interface" "carte" {
  name                = var.nom
  location            = var.region
  resource_group_name = azurerm_resource_group.g.name

  ip_configuration {
    name                          = "principale"
    subnet_id                     = azurerm_subnet.reseau.id
    private_ip_address_allocation = "Dynamic"
    public_ip_address_id          = azurerm_public_ip.ip.id
  }
}

resource "azurerm_linux_virtual_machine" "machine" {
  name                  = var.nom
  location              = var.region
  resource_group_name   = azurerm_resource_group.g.name
  size                  = var.taille
  admin_username        = "fraudexa"
  network_interface_ids = [azurerm_network_interface.carte.id]

  admin_ssh_key {
    username   = "fraudexa"
    public_key = var.cle_ssh
  }

  os_disk {
    caching              = "ReadWrite"
    storage_account_type = "StandardSSD_LRS"
    disk_size_gb         = 64
  }

  source_image_reference {
    publisher = "Canonical"
    offer     = "ubuntu-24_04-lts"
    sku       = "server"
    version   = "latest"
  }
}

output "adresse" {
  value = azurerm_public_ip.ip.ip_address
}
