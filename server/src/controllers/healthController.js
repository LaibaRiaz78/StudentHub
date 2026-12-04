const { pool } = require('../config/database');

async function healthController(_request, response) {
  try {
    await pool.query('SELECT 1');
    response.status(200).json({
      status: 'ok',
      service: 'StudentHub API',
      database: 'connected',
    });
  } catch (error) {
    console.warn(`Health check could not reach MySQL (${error.code || 'UNKNOWN_ERROR'}).`);
    response.status(503).json({
      status: 'degraded',
      service: 'StudentHub API',
      database: 'disconnected',
    });
  }
}

module.exports = healthController;
