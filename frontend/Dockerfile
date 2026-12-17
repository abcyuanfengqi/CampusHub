# 前端镜像：Node 构建 → Nginx 托管静态资源并反向代理 /api
FROM node:22-alpine AS build
WORKDIR /build
COPY package*.json ./
RUN npm ci --silent || npm install --silent
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /build/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80