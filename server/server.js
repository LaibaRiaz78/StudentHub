require('dotenv').config();

const port = Number(process.env.PORT) || 4000;

async function startServer() {
  let closePool;

  try {
    const database = require('./src/config/database');
    closePool = database.closePool;
    await database.testConnection();
    console.log('MySQL connection established.');

    const app = require('./src/app');
    const server = app.listen(port, () => {
      console.log(`StudentHub API listening on port ${port}.`);
    });

    const shutdown = () => {
      server.close(async () => {
        await closePool();
        process.exit(0);
      });
    };

    process.once('SIGINT', shutdown);
    process.once('SIGTERM', shutdown);
  } catch (error) {
    const reason = error.code
      ? `database connection failed (${error.code})`
      : error.message;
    console.error(`Unable to start StudentHub API: ${reason}.`);
    if (closePool) {
      await closePool();
    }
    process.exitCode = 1;
  }
}

startServer();
