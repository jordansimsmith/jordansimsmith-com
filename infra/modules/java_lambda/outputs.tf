output "lambda_role_name" {
  value = aws_iam_role.lambda_role.name
}

output "lambda_functions" {
  value = aws_lambda_function.lambda
}

output "lambda_aliases" {
  value = aws_lambda_alias.live
}
