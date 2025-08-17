# EventBridge 스케줄러 수동 설정 가이드

## 🚨 현재 상황
Terraform에서 EventBridge cron 표현식 형식 오류로 인해 Lambda 스케줄러가 자동 생성되지 않았습니다.
Lambda 함수는 정상적으로 배포되었으나, 스케줄 규칙을 수동으로 설정해야 합니다.

## 📋 배포된 Lambda 함수
- **시작 함수**: `workith-mail-dev-start-instance`
- **중지 함수**: `workith-mail-dev-stop-instance`
- **대상 EC2 인스턴스**: `i-08379bd94005f2b90`

## 🔧 AWS Console에서 수동 설정

### 1. EventBridge 규칙 생성 (인스턴스 시작)

1. AWS Console > EventBridge > Rules 이동
2. "Create rule" 클릭
3. 다음 설정 입력:
   - **Name**: `workith-mail-dev-start-schedule`
   - **Description**: `Start EC2 instance on weekdays at 9 AM KST`
   - **Event bus**: `default`
   - **Rule type**: `Schedule`
   
4. Schedule pattern:
   - **Schedule type**: `Cron-based schedule`
   - **Cron expression**: `0 0 ? * MON-FRI *` (UTC 기준, KST 09:00)
   
5. Target 설정:
   - **Target type**: `AWS service`
   - **Select a target**: `Lambda function`
   - **Function**: `workith-mail-dev-start-instance`
   
6. "Create" 클릭

### 2. EventBridge 규칙 생성 (인스턴스 중지)

1. AWS Console > EventBridge > Rules 이동
2. "Create rule" 클릭
3. 다음 설정 입력:
   - **Name**: `workith-mail-dev-stop-schedule`
   - **Description**: `Stop EC2 instance on weekdays at 7 PM KST`
   - **Event bus**: `default`
   - **Rule type**: `Schedule`
   
4. Schedule pattern:
   - **Schedule type**: `Cron-based schedule`
   - **Cron expression**: `0 10 ? * MON-FRI *` (UTC 기준, KST 19:00)
   
5. Target 설정:
   - **Target type**: `AWS service`
   - **Select a target**: `Lambda function`
   - **Function**: `workith-mail-dev-stop-instance`
   
6. "Create" 클릭

## 🔍 AWS CLI로 설정

```bash
# 1. 시작 스케줄 규칙 생성
aws events put-rule \
  --name workith-mail-dev-start-schedule \
  --schedule-expression "cron(0 0 ? * MON-FRI *)" \
  --description "Start EC2 instance on weekdays at 9 AM KST" \
  --region ap-northeast-2

# 2. 시작 Lambda 타겟 추가
aws events put-targets \
  --rule workith-mail-dev-start-schedule \
  --targets "Id"="1","Arn"="arn:aws:lambda:ap-northeast-2:935827529759:function:workith-mail-dev-start-instance" \
  --region ap-northeast-2

# 3. Lambda 권한 추가 (시작)
aws lambda add-permission \
  --function-name workith-mail-dev-start-instance \
  --statement-id AllowExecutionFromCloudWatchStart \
  --action lambda:InvokeFunction \
  --principal events.amazonaws.com \
  --source-arn arn:aws:events:ap-northeast-2:935827529759:rule/workith-mail-dev-start-schedule \
  --region ap-northeast-2

# 4. 중지 스케줄 규칙 생성
aws events put-rule \
  --name workith-mail-dev-stop-schedule \
  --schedule-expression "cron(0 10 ? * MON-FRI *)" \
  --description "Stop EC2 instance on weekdays at 7 PM KST" \
  --region ap-northeast-2

# 5. 중지 Lambda 타겟 추가
aws events put-targets \
  --rule workith-mail-dev-stop-schedule \
  --targets "Id"="1","Arn"="arn:aws:lambda:ap-northeast-2:935827529759:function:workith-mail-dev-stop-instance" \
  --region ap-northeast-2

# 6. Lambda 권한 추가 (중지)
aws lambda add-permission \
  --function-name workith-mail-dev-stop-instance \
  --statement-id AllowExecutionFromCloudWatchStop \
  --action lambda:InvokeFunction \
  --principal events.amazonaws.com \
  --source-arn arn:aws:events:ap-northeast-2:935827529759:rule/workith-mail-dev-stop-schedule \
  --region ap-northeast-2
```

## ✅ 설정 확인

### Lambda 함수 테스트
```bash
# 시작 함수 수동 실행
aws lambda invoke \
  --function-name workith-mail-dev-start-instance \
  --region ap-northeast-2 \
  output.json

# 중지 함수 수동 실행  
aws lambda invoke \
  --function-name workith-mail-dev-stop-instance \
  --region ap-northeast-2 \
  output.json

# EC2 인스턴스 상태 확인
aws ec2 describe-instances \
  --instance-ids i-08379bd94005f2b90 \
  --query 'Reservations[0].Instances[0].State.Name' \
  --region ap-northeast-2
```

### EventBridge 규칙 확인
```bash
# 규칙 목록 확인
aws events list-rules --region ap-northeast-2

# 특정 규칙의 타겟 확인
aws events list-targets-by-rule \
  --rule workith-mail-dev-start-schedule \
  --region ap-northeast-2
```

## 📅 스케줄 시간표

| 작업 | UTC 시간 | KST 시간 | 요일 |
|------|----------|----------|------|
| EC2 시작 | 00:00 | 09:00 | 월-금 |
| EC2 중지 | 10:00 | 19:00 | 월-금 |

## ⚠️ 주의사항

1. **시간대**: EventBridge는 UTC 시간을 사용합니다. KST는 UTC+9입니다.
2. **권한**: Lambda 함수가 EC2 인스턴스를 시작/중지할 수 있는 IAM 권한이 필요합니다.
3. **비용**: 평일에만 인스턴스가 실행되어 약 60% 비용 절감 효과가 있습니다.

## 🔄 Terraform 코드 수정 (향후)

EventBridge 규칙을 Terraform으로 관리하려면 다음과 같이 수정:

```hcl
# modules/lambda/main.tf
resource "aws_cloudwatch_event_rule" "start_instance" {
  name                = "${var.project_name}-${var.environment}-start-schedule"
  description         = "Start EC2 instance on weekdays at 9 AM KST"
  schedule_expression = "cron(0 0 ? * MON-FRI *)"  # 올바른 형식
  
  tags = {
    Name = "${var.project_name}-${var.environment}-start-rule"
  }
}
```

## 📝 문제 해결

### Lambda 함수가 실행되지 않는 경우
1. CloudWatch Logs에서 오류 확인: `/aws/lambda/workith-mail-dev-start-instance`
2. Lambda 함수의 IAM 역할 확인
3. EventBridge 규칙의 상태가 "Enabled"인지 확인

### EC2 인스턴스가 시작/중지되지 않는 경우
1. Lambda 함수의 환경 변수에서 인스턴스 ID 확인
2. IAM 역할에 EC2 권한이 있는지 확인
3. 인스턴스가 이미 원하는 상태인지 확인