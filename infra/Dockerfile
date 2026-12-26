# Boîte à outils : Azure CLI, Terraform et Ansible, sans rien installer sur le PC.
FROM hashicorp/terraform:1.15 AS terraform
FROM mcr.microsoft.com/azure-cli:latest
COPY --from=terraform /bin/terraform /usr/local/bin/terraform
RUN tdnf install -y openssh-clients && python3 -m venv /ansible && /ansible/bin/pip install --no-cache-dir ansible-core
ENV PATH=/ansible/bin:$PATH AZURE_CORE_LOGIN_EXPERIENCE_V2=off
WORKDIR /projet/infra
