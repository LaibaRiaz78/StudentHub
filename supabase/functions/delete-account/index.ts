import {
  getRequestUser,
  isAdmin,
  jsonResponse,
  serviceClient,
} from "../_shared/auth.ts";

const uuidPattern =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return jsonResponse({});
  if (request.method !== "POST") {
    return jsonResponse({ error: "Method not allowed." }, 405);
  }

  try {
    const caller = await getRequestUser(request);
    if (!caller) {
      return jsonResponse({ error: "A valid user session is required." }, 401);
    }

    const input = await request.json().catch(() => ({}));
    const requestedUserId = typeof input.userId === "string"
      ? input.userId
      : null;
    const targetUserId = requestedUserId ?? caller.id;
    if (!uuidPattern.test(targetUserId)) {
      return jsonResponse({ error: "Invalid account id." }, 400);
    }

    const callerIsAdmin = await isAdmin(caller.id);
    if (targetUserId !== caller.id) {
      if (!callerIsAdmin) {
        return jsonResponse({ error: "Admin authorization is required." }, 403);
      }
      const { data: target, error: targetError } = await serviceClient
        .from("student_details")
        .select("user_id")
        .eq("user_id", targetUserId)
        .maybeSingle();
      if (targetError) throw targetError;
      if (!target) {
        return jsonResponse({
          error: "Only student accounts can be deleted here.",
        }, 404);
      }
    } else {
      if (callerIsAdmin) {
        return jsonResponse({
          error: "Admin accounts cannot be deleted from the app.",
        }, 403);
      }
      const { data: student, error: studentError } = await serviceClient
        .from("student_details")
        .select("user_id")
        .eq("user_id", caller.id)
        .maybeSingle();
      if (studentError) throw studentError;
      if (!student) {
        return jsonResponse({
          error: "Only student accounts can be deleted here.",
        }, 403);
      }
    }

    const { error } = await serviceClient.auth.admin.deleteUser(targetUserId);
    if (error) throw error;
    return jsonResponse({ success: true });
  } catch (error) {
    console.error("delete-account failed", error);
    return jsonResponse(
      { error: "Unable to securely delete the account." },
      500,
    );
  }
});
