function errorHandler(error, _request, response, next) {
  if (response.headersSent) {
    return next(error);
  }

  const status = error.status || error.statusCode || 500;
  const message = status >= 500 ? 'Internal server error' : error.message;

  if (status >= 500) {
    console.error(`Request failed (${error.code || 'UNHANDLED_ERROR'}).`);
  }

  return response.status(status).json({ error: message });
}

module.exports = errorHandler;
