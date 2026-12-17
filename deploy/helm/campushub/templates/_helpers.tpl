{{- define "campushub.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "campushub.fullname" -}}
{{- printf "%s-%s" .Release.Name (include "campushub.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "campushub.labels" -}}
app.kubernetes.io/name: {{ include "campushub.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end -}}

{{- define "campushub.secretCheck" -}}
{{- if or (empty .Values.secrets.dbPassword) (empty .Values.secrets.redisPassword) (empty .Values.secrets.rabbitmqPassword) (empty .Values.secrets.jwtSecret) -}}
{{- fail "secrets.dbPassword / redisPassword / rabbitmqPassword / jwtSecret 必填，请通过 --set 或 --values 注入，禁止使用默认密钥" -}}
{{- end -}}
{{- end -}}