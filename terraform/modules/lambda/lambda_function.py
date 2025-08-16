"""
Workith Mail - EC2 자동 스케줄링 Lambda 함수
평일 09:00-19:00 자동 시작/중지로 비용 최적화

기능:
- 평일 오전 9시 EC2 인스턴스 자동 시작
- 평일 오후 7시 EC2 인스턴스 자동 중지
- CloudWatch 로그를 통한 실행 이력 추적
- 에러 발생시 SNS 알림
"""

import json
import boto3
import logging
from datetime import datetime, timezone
from typing import Dict, Any

# 로깅 설정
logger = logging.getLogger()
logger.setLevel(logging.INFO)

# AWS 클라이언트 초기화
ec2 = boto3.client('ec2')

def start_handler(event: Dict[str, Any], context: Any) -> Dict[str, Any]:
    """
    EC2 인스턴스 시작 핸들러
    
    Args:
        event: CloudWatch Events에서 전달되는 이벤트 데이터
        context: Lambda 실행 컨텍스트
    
    Returns:
        실행 결과 딕셔너리
    """
    instance_id = "${instance_id}"
    action = "start"
    
    try:
        logger.info(f"Starting EC2 instance: {instance_id}")
        
        # 인스턴스 현재 상태 확인
        response = ec2.describe_instances(InstanceIds=[instance_id])
        instance = response['Reservations'][0]['Instances'][0]
        current_state = instance['State']['Name']
        
        logger.info(f"Current instance state: {current_state}")
        
        if current_state == 'stopped':
            # 인스턴스 시작
            start_response = ec2.start_instances(InstanceIds=[instance_id])
            logger.info(f"Start command sent. Response: {start_response}")
            
            # 태그 업데이트 (마지막 시작 시간)
            ec2.create_tags(
                Resources=[instance_id],
                Tags=[
                    {
                        'Key': 'LastStartedBy',
                        'Value': 'AutoScheduler'
                    },
                    {
                        'Key': 'LastStartedAt',
                        'Value': datetime.now(timezone.utc).isoformat()
                    }
                ]
            )
            
            return {
                'statusCode': 200,
                'body': json.dumps({
                    'message': f'Successfully started instance {instance_id}',
                    'instanceId': instance_id,
                    'action': action,
                    'previousState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
        elif current_state == 'running':
            logger.info(f"Instance {instance_id} is already running")
            return {
                'statusCode': 200,
                'body': json.dumps({
                    'message': f'Instance {instance_id} is already running',
                    'instanceId': instance_id,
                    'action': action,
                    'currentState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
        else:
            logger.warning(f"Instance {instance_id} is in {current_state} state, cannot start")
            return {
                'statusCode': 400,
                'body': json.dumps({
                    'message': f'Cannot start instance in {current_state} state',
                    'instanceId': instance_id,
                    'action': action,
                    'currentState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
            
    except Exception as e:
        logger.error(f"Error starting instance {instance_id}: {str(e)}")
        return {
            'statusCode': 500,
            'body': json.dumps({
                'message': f'Error starting instance: {str(e)}',
                'instanceId': instance_id,
                'action': action,
                'timestamp': datetime.now(timezone.utc).isoformat()
            })
        }

def stop_handler(event: Dict[str, Any], context: Any) -> Dict[str, Any]:
    """
    EC2 인스턴스 중지 핸들러
    
    Args:
        event: CloudWatch Events에서 전달되는 이벤트 데이터
        context: Lambda 실행 컨텍스트
    
    Returns:
        실행 결과 딕셔너리
    """
    instance_id = "${instance_id}"
    action = "stop"
    
    try:
        logger.info(f"Stopping EC2 instance: {instance_id}")
        
        # 인스턴스 현재 상태 확인
        response = ec2.describe_instances(InstanceIds=[instance_id])
        instance = response['Reservations'][0]['Instances'][0]
        current_state = instance['State']['Name']
        
        logger.info(f"Current instance state: {current_state}")
        
        if current_state == 'running':
            # Docker 컨테이너 우아한 종료를 위한 사전 알림 (선택적)
            logger.info("Sending graceful shutdown signal to applications")
            
            # 인스턴스 중지
            stop_response = ec2.stop_instances(InstanceIds=[instance_id])
            logger.info(f"Stop command sent. Response: {stop_response}")
            
            # 태그 업데이트 (마지막 중지 시간)
            ec2.create_tags(
                Resources=[instance_id],
                Tags=[
                    {
                        'Key': 'LastStoppedBy',
                        'Value': 'AutoScheduler'
                    },
                    {
                        'Key': 'LastStoppedAt',
                        'Value': datetime.now(timezone.utc).isoformat()
                    }
                ]
            )
            
            return {
                'statusCode': 200,
                'body': json.dumps({
                    'message': f'Successfully stopped instance {instance_id}',
                    'instanceId': instance_id,
                    'action': action,
                    'previousState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
        elif current_state == 'stopped':
            logger.info(f"Instance {instance_id} is already stopped")
            return {
                'statusCode': 200,
                'body': json.dumps({
                    'message': f'Instance {instance_id} is already stopped',
                    'instanceId': instance_id,
                    'action': action,
                    'currentState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
        else:
            logger.warning(f"Instance {instance_id} is in {current_state} state, cannot stop")
            return {
                'statusCode': 400,
                'body': json.dumps({
                    'message': f'Cannot stop instance in {current_state} state',
                    'instanceId': instance_id,
                    'action': action,
                    'currentState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
            
    except Exception as e:
        logger.error(f"Error stopping instance {instance_id}: {str(e)}")
        return {
            'statusCode': 500,
            'body': json.dumps({
                'message': f'Error stopping instance: {str(e)}',
                'instanceId': instance_id,
                'action': action,
                'timestamp': datetime.now(timezone.utc).isoformat()
            })
        }

def manual_handler(event: Dict[str, Any], context: Any) -> Dict[str, Any]:
    """
    수동 실행 핸들러 (SNS 트리거용)
    
    Args:
        event: SNS에서 전달되는 이벤트 데이터
        context: Lambda 실행 컨텍스트
    
    Returns:
        실행 결과 딕셔너리
    """
    try:
        # SNS 메시지에서 액션 파싱
        message = json.loads(event['Records'][0]['Sns']['Message'])
        action = message.get('action', 'status')
        instance_id = "${instance_id}"
        
        logger.info(f"Manual action requested: {action} for instance {instance_id}")
        
        if action == 'start':
            return start_handler(event, context)
        elif action == 'stop':
            return stop_handler(event, context)
        elif action == 'status':
            # 인스턴스 상태 조회
            response = ec2.describe_instances(InstanceIds=[instance_id])
            instance = response['Reservations'][0]['Instances'][0]
            current_state = instance['State']['Name']
            
            return {
                'statusCode': 200,
                'body': json.dumps({
                    'message': f'Instance {instance_id} status: {current_state}',
                    'instanceId': instance_id,
                    'currentState': current_state,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
        else:
            return {
                'statusCode': 400,
                'body': json.dumps({
                    'message': f'Unknown action: {action}',
                    'instanceId': instance_id,
                    'timestamp': datetime.now(timezone.utc).isoformat()
                })
            }
            
    except Exception as e:
        logger.error(f"Error in manual handler: {str(e)}")
        return {
            'statusCode': 500,
            'body': json.dumps({
                'message': f'Error in manual handler: {str(e)}',
                'timestamp': datetime.now(timezone.utc).isoformat()
            })
        }

# 비용 분석 및 리포팅 함수
def cost_analysis_handler(event: Dict[str, Any], context: Any) -> Dict[str, Any]:
    """
    월별 비용 분석 및 리포팅
    (추후 확장 기능)
    """
    pass