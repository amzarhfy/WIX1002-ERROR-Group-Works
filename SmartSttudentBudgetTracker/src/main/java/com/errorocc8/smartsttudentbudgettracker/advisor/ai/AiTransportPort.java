package com.errorocc8.smartsttudentbudgettracker.advisor.ai;

import com.errorocc8.smartsttudentbudgettracker.service.AIServiceException;

/**
 * Application port abstracting the single central external AI transport seam
 * backed by {@code AIHelper.ask(String)}.
 */
public interface AiTransportPort {

    /** Sends one framed advisory prompt and returns the logged reply. */
    String ask(String prompt) throws AIServiceException;
}
