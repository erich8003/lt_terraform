output "endpoint" {
  description = "Endpoint de LocalStack visto desde dentro del clúster."
  value       = "http://localstack.${var.namespace}.svc.cluster.local:4566"
}

output "queues" {
  value = keys(local.queues)
}

output "ready" {
  description = "Marcador de dependencia: temas, colas, suscripciones y bucket creados."
  value = concat(
    [for s in aws_sns_topic_subscription.sub : s.id],
    [aws_s3_bucket_public_access_block.receipts.id]
  )
}
