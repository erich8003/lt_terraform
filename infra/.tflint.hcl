# Las versiones de Terraform y de los providers se fijan una sola vez en
# envs/local/versions.tf; los módulos las heredan, por eso no se exigen en cada módulo.
rule "terraform_required_version" {
  enabled = false
}

rule "terraform_required_providers" {
  enabled = false
}
