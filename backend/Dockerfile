FROM node:20-alpine
WORKDIR /app
COPY package*.json ./
RUN npm install --omit=dev
COPY lahza-server.js stripe-server.js ./
ENV PORT=8080
EXPOSE 8080
CMD ["npm", "start"]
