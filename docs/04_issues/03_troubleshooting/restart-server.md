  📌 즉시 해결하려면:

  EC2에서 다음 명령 실행:
  ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221
  cd /opt/workith-mail
  docker-compose -f docker-compose.aws.yml pull frontend
  docker-compose -f docker-compose.aws.yml up -d frontend