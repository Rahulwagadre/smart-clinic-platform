interface Context {
  request: Request;
  env: { API_ORIGIN?: string };
}

/**
 * Runs on Cloudflare Pages and forwards every /api request to the server. The browser then sees one address,
 * so the login cookie works. API_ORIGIN is set in the Pages project, for example https://my-clinic.duckdns.org.
 */
export const onRequest = ({ request, env }: Context): Promise<Response> | Response => {
  if (!env.API_ORIGIN) {
    return Response.json({ code: "NOT_CONFIGURED", message: "The server address is not set." }, { status: 503 });
  }
  const { pathname, search } = new URL(request.url);
  return fetch(new Request(env.API_ORIGIN + pathname + search, request));
};
