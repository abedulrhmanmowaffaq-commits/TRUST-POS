FROM node:20-alpine
WORKDIR /app
COPY package*.json ./
RUN npm install --omit=dev
COPY stripe-server.js lahza-server.js ./
COPY public ./public
ENV PORT=8080
EXPOSE 8080
CMD ["npm", "start"]
