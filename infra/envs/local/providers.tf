# kubernetes y helm leen el kubeconfig que escribe kind. Por eso scripts/up.ps1 aplica en etapas:
# primero el clúster (kind_cluster), luego el resto.
provider "kubernetes" {
  config_path = var.kubeconfig_path
}

provider "helm" {
  kubernetes {
    config_path = var.kubeconfig_path
  }
}

# LocalStack (emulación de AWS) se alcanza con un port-forward temporal a 127.0.0.1:4566.
provider "aws" {
  region                      = "us-east-1"
  access_key                  = "test"
  secret_key                  = "test"
  skip_credentials_validation = true
  skip_metadata_api_check     = true
  skip_requesting_account_id  = true
  s3_use_path_style           = true

  endpoints {
    s3  = var.localstack_endpoint
    sns = var.localstack_endpoint
    sqs = var.localstack_endpoint
    iam = var.localstack_endpoint
  }
}
