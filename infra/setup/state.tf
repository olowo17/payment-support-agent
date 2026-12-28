# Holds the state file, so this Mac and GitHub share the same one
resource "aws_s3_bucket" "state" {
  bucket = "payment-support-agent-state-809228743658"

  # Losing the state file would be painful, so Terraform refuses to delete this
  lifecycle {
    prevent_destroy = true
  }
}

# Keeps old copies, in case one gets damaged
resource "aws_s3_bucket_versioning" "state" {
  bucket = aws_s3_bucket.state.id

  versioning_configuration {
    status = "Enabled"
  }
}

# It has passwords in it, so it can never be made public
resource "aws_s3_bucket_public_access_block" "state" {
  bucket = aws_s3_bucket.state.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}
