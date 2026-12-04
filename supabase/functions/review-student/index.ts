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
    const user = await getRequestUser(request);
    if (!user) {
      return jsonResponse({ error: "A valid user session is required." }, 401);
    }
    if (!(await isAdmin(user.id))) {
      return jsonResponse({ error: "Admin authorization is required." }, 403);
    }

    const input = await request.json();
    const studentId = typeof input.studentId === "string"
      ? input.studentId
      : "";
    const status = input.status;
    const reason = typeof input.rejectionReason === "string"
      ? input.rejectionReason.trim()
      : "";

    if (!uuidPattern.test(studentId)) {
      return jsonResponse({ error: "Invalid student record id." }, 400);
    }
    if (status !== "APPROVED" && status !== "REJECTED") {
      return jsonResponse(
        { error: "Status must be APPROVED or REJECTED." },
        400,
      );
    }
    if (status === "REJECTED" && !reason) {
      return jsonResponse({ error: "A rejection reason is required." }, 400);
    }
    if (reason.length > 2000) {
      return jsonResponse({
        error: "The rejection reason must be 2,000 characters or fewer.",
      }, 400);
    }

    const { data, error } = await serviceClient
      .from("student_details")
      .update({
        approval_status: status === "APPROVED" ? "Approved" : "Rejected",
        rejection_reason: status === "REJECTED" ? reason : null,
      })
      .eq("id", studentId)
      .eq("approval_status", "Pending")
      .select("id")
      .maybeSingle();

    if (error) throw error;
    if (!data) {
      return jsonResponse({
        error: "Student was not found or is no longer pending review.",
      }, 409);
    }
    return jsonResponse({ success: true });
  } catch (error) {
    console.error("review-student failed", error);
    return jsonResponse(
      { error: "Unable to update the application status." },
      500,
    );
  }
});
