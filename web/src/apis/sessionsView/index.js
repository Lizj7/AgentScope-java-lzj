import {
  postJson,
  postFile,
  postForm,
  getFile,
  putJson,
  get,
} from "../../plugin/request";

export function sessionsListApi() {
    const params = {
        url: "/api/v1/sessions",
    };
    return get(params);
}

export function sessionsListById(id) {
    const params = {
        url: `/api/v1/sessions/${id}`,
    };
    return get(params);
}

export function sessionsCreateApi(data) {
    const params = {
        url: "/api/v1/sessions",
        data
    };
    return postJson(params);
}

export function sessionsUpdateApi(id, data) {
    const params = {
        url: `/api/v1/sessions/${id}`,
        data
    };
    return postJson(params);
}
export function sessionsRetryApi(id) {
    const params = {
        url: `/api/v1/sessions/${id}/retry`,
    };
    return postJson(params);
}
export function sessionsRespondApi(data) {
    const {sessionId, interactionId, ...rest} = data;
    const params = {
        url: `/api/v1/sessions/${sessionId}/interactions/${interactionId}/respond`,
        data: rest
    };
    return postJson(params);
}