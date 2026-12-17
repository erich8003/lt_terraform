terraform {
  required_providers {
    helm = { source = "hashicorp/helm" }
    aws  = { source = "hashicorp/aws" }
  }
}

locals {
  topics = ["user-events", "order-events", "payment-events"]

  # cola → temas a los que se suscribe (contracts/events.md)
  queues = {
    "user-q"         = ["user-events"]
    "payment-q"      = ["order-events"]
    "order-q"        = ["payment-events"]
    "notification-q" = ["order-events", "payment-events"]
  }

  subscriptions = merge([
    for queue, topics in local.queues : {
      for topic in topics : "${topic}->${queue}" => { queue = queue, topic = topic }
    }
  ]...)
}

# --- LocalStack Community: emula S3, SNS y SQS --------------------------------------------------
resource "helm_release" "localstack" {
  name       = "localstack"
  namespace  = var.namespace
  repository = "https://helm.localstack.cloud"
  chart      = "localstack"
  version    = "0.6.22"
  wait       = true
  timeout    = 600

  values = [yamlencode({
    # Versión fijada: las 2026.x exigen un token de licencia; la 4.14.0 es la última sin él.
    image       = { tag = "4.14.0" }
    service     = { type = "ClusterIP" }
    persistence = { enabled = false }
    extraEnvVars = [
      { name = "SERVICES", value = "s3,sns,sqs" },
      { name = "DEBUG", value = "0" },
    ]
    resources = {
      requests = { cpu = "100m", memory = "256Mi" }
      limits   = { cpu = "1", memory = "768Mi" }
    }
  })]
}

# --- Temas SNS --------------------------------------------------------------------------------
resource "aws_sns_topic" "topic" {
  for_each = toset(local.topics)
  name     = each.key
  tags     = var.tags

  # Cifrado en reposo (CKV_AWS_26). Clave administrada por el servicio.
  kms_master_key_id = "alias/aws/sns"

  depends_on = [helm_release.localstack]
}

# --- Colas SQS con su DLQ ---------------------------------------------------------------------
resource "aws_sqs_queue" "dlq" {
  for_each = local.queues
  name     = "${each.key}-dlq"
  tags     = var.tags

  sqs_managed_sse_enabled = true # cifrado en reposo (CKV_AWS_27)

  depends_on = [helm_release.localstack]
}

resource "aws_sqs_queue" "queue" {
  for_each = local.queues

  name                       = each.key
  visibility_timeout_seconds = var.visibility_timeout_seconds
  sqs_managed_sse_enabled    = true # cifrado en reposo (CKV_AWS_27)
  tags                       = var.tags

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.dlq[each.key].arn
    maxReceiveCount     = var.max_receive_count
  })
}

data "aws_iam_policy_document" "sns_to_sqs" {
  for_each = local.queues

  statement {
    effect    = "Allow"
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.queue[each.key].arn]
    principals {
      type        = "Service"
      identifiers = ["sns.amazonaws.com"]
    }
    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [for t in each.value : aws_sns_topic.topic[t].arn]
    }
  }
}

resource "aws_sqs_queue_policy" "queue" {
  for_each  = local.queues
  queue_url = aws_sqs_queue.queue[each.key].id
  policy    = data.aws_iam_policy_document.sns_to_sqs[each.key].json
}

resource "aws_sns_topic_subscription" "sub" {
  for_each = local.subscriptions

  topic_arn            = aws_sns_topic.topic[each.value.topic].arn
  protocol             = "sqs"
  endpoint             = aws_sqs_queue.queue[each.value.queue].arn
  raw_message_delivery = true

  depends_on = [aws_sqs_queue_policy.queue]
}

# --- S3: comprobantes, con bloqueo de acceso público ------------------------------------------
resource "aws_s3_bucket" "receipts" {
  bucket        = "receipts"
  force_destroy = true
  tags          = var.tags

  depends_on = [helm_release.localstack]
}

resource "aws_s3_bucket_public_access_block" "receipts" {
  bucket                  = aws_s3_bucket.receipts.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "receipts" {
  bucket = aws_s3_bucket.receipts.id
  versioning_configuration {
    status = "Enabled"
  }
}
