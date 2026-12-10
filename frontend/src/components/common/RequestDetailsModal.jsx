import React, { useState, useEffect } from 'react';
import { Eye, Download, X, FileText, CheckCircle2, Clock, AlertCircle, Loader2, Ban } from 'lucide-react';
import { COLLEGE_LOGO } from '../../constants/branding';
import { requestsApi, seminarInspectionApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import { StatusBadge } from './StatusBadge';
import { PdfPreviewModal } from './PdfPreviewModal';
import { CancelApprovedModal } from './CancelApprovedModal';
import SeminarInspectionModal from '../seminar/SeminarInspectionModal';
import { downloadOrOpenPdf } from '../../utils/fileDownloader';

export const RequestDetailsModal = ({
  isOpen,
  onClose,
  request,
  onRefresh = null,
  onCancelRequest = null,
}) => {
  const { isAOAdmin } = useAuth();
  const [details, setDetails] = useState(request);
  const [loading, setLoading] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [showPreviewModal, setShowPreviewModal] = useState(false);
  const [cachedPdfBlob, setCachedPdfBlob] = useState(null);
  const [showCancelModal, setShowCancelModal] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelling, setCancelling] = useState(false);
  const [inspections, setInspections] = useState([]);
  const [downloadingReportKey, setDownloadingReportKey] = useState(null);
  const [activeInspectionModal, setActiveInspectionModal] = useState(null);

  const reqId = request?.requestId || request?.bookingId || request?.id;

  useEffect(() => {
    if (!isOpen || !reqId) {
      setCachedPdfBlob(null);
      setInspections([]);
      setActiveInspectionModal(null);
      return;
    }

    setDetails(request);

    // Fetch full request details if raw object or deep fields are missing
    let isCancelled = false;
    const fetchFullDetails = async () => {
      try {
        setLoading(true);
        const res = await requestsApi.getRequestDetails(reqId);
        if (!isCancelled && res?.data) {
          setDetails(res.data);
        }
      } catch (err) {
        console.warn('Could not fetch expanded request details, using passed object:', err);
      } finally {
        if (!isCancelled) setLoading(false);
      }
    };

    fetchFullDetails();

    // Fetch seminar inspection record(s) if applicable
    const isSeminar = request?.service === 'Seminar Hall' || request?.serviceCategory === 'SEMINAR';
    if (isSeminar) {
      seminarInspectionApi.getInspectionsByBooking(reqId)
        .then((res) => {
          const list = Array.isArray(res?.data) ? res.data : (res?.data ? [res.data] : []);
          if (!isCancelled) {
            if (list.length > 0) {
              setInspections(list);
            } else {
              seminarInspectionApi.getInspectionByBooking(reqId, request?.date || request?.rawObject?.date)
                .then((singleRes) => {
                  if (!isCancelled && singleRes?.data) {
                    setInspections([singleRes.data]);
                  }
                })
                .catch(() => {
                  if (!isCancelled) setInspections([]);
                });
            }
          }
        })
        .catch(() => {
          seminarInspectionApi.getInspectionByBooking(reqId, request?.date || request?.rawObject?.date)
            .then((singleRes) => {
              if (!isCancelled && singleRes?.data) {
                setInspections([singleRes.data]);
              }
            })
            .catch(() => {
              if (!isCancelled) setInspections([]);
            });
        });
    }

    return () => {
      isCancelled = true;
    };
  }, [isOpen, reqId]);

  if (!isOpen || !details) return null;

  const rawStatus = details.status || '';
  const normStatus = String(rawStatus).trim().toUpperCase().replace(/[\s-]+/g, '_');
  const isApproved = [
    'APPROVED',
    'AO_APPROVED',
    'AO_DIRECT_APPROVED',
    'BOOKED',
    'CONFIRMED',
    'SCHEDULED',
    'READY_FOR_COLLECTION',
    'COLLECTED',
    'READY'
  ].includes(normStatus);

  const isCancellable = [
    'APPROVED',
    'AO_APPROVED',
    'AO_DIRECT_APPROVED',
    'BOOKED',
    'CONFIRMED',
    'SCHEDULED',
    'READY',
    'READY_FOR_COLLECTION',
    'CANCELLATION_REQUESTED'
  ].includes(normStatus);

  const isRejected = ['REJECTED', 'AO_REJECTED'].includes(normStatus);
  const isCancelled = ['CANCELLED', 'CANCELED'].includes(normStatus);
  const isPending = !isApproved && !isRejected && !isCancelled;

  const status = rawStatus ? rawStatus.toUpperCase() : 'PENDING';

  const handleExecuteCancel = async () => {
    try {
      setCancelling(true);
      await requestsApi.cancelApproved(reqId, cancelReason);
      setDetails(prev => ({
        ...prev,
        status: 'CANCELLED',
        cancellationReason: cancelReason
      }));
      setShowCancelModal(false);
      if (onRefresh) onRefresh();
    } catch (err) {
      alert(err.response?.data?.message || err.message || 'Error cancelling request');
    } finally {
      setCancelling(false);
    }
  };

  const service = details.service || 'Service';
  const raw = details.rawObject || details;

  // Format filename: <Service>_Request_<RequestID>.pdf
  const getCleanFilename = () => {
    let cleanService = service.replace(/[^a-zA-Z0-9]/g, '_');
    if (cleanService === 'Seminar_Hall') cleanService = 'Seminar';
    if (cleanService.includes('Meals')) cleanService = 'Meals';
    const cleanId = reqId ? reqId.replace(/[^a-zA-Z0-9_-]/g, '_') : 'DOC';
    return `${cleanService}_Request_${cleanId}.pdf`;
  };

  const handleDownloadPdf = async () => {
    if (downloading) return;
    setDownloading(true);

    try {
      let blob = cachedPdfBlob;
      if (!blob) {
        const fetched = await requestsApi.getRequestPdfBlob(reqId);
        blob = new Blob([fetched], { type: 'application/pdf' });
        setCachedPdfBlob(blob);
      }

      const filename = getCleanFilename();
      await downloadOrOpenPdf(blob, filename);
    } catch (err) {
      console.error('Error downloading PDF:', err);
      alert(err.message || 'Unable to generate or open PDF. Please try again.');
    } finally {
      setDownloading(false);
    }
  };

  const handleDownloadInspectionPdf = async (insp, stage = null) => {
    if (!insp || downloadingReportKey) return;
    const key = `${insp.id}-${stage || 'ALL'}`;
    try {
      setDownloadingReportKey(key);
      const res = await seminarInspectionApi.downloadPdf(insp.id, stage);
      const rawBlob = res instanceof Blob ? res : (res?.data ?? res);
      const prefix =
        stage === 'PRE_EVENT'
          ? 'NEC_PreEvent_Inspection_Report_'
          : stage === 'POST_EVENT'
            ? 'NEC_PostEvent_Inspection_Report_'
            : 'NEC_Inspection_Report_';
      const filename = `${prefix}${insp.bookingId}_${insp.occurrenceDate}.pdf`;
      await downloadOrOpenPdf(new Blob([rawBlob], { type: 'application/pdf' }), filename);
    } catch (e) {
      console.error('Failed to download inspection report:', e);
      alert(e?.response?.data?.message || e?.message || 'Failed to download inspection report');
    } finally {
      setDownloadingReportKey(null);
    }
  };

  const formatInspectionDateTime = (dt) => {
    if (!dt) return '—';
    try {
      const parsed = new Date(dt);
      if (Number.isNaN(parsed.getTime())) return String(dt);
      return parsed.toLocaleString('en-IN', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return String(dt);
    }
  };

  const handleOpenPreview = async () => {
    setShowPreviewModal(true);
  };

  // Helper date formatter: YYYY-MM-DD -> DD-MM-YYYY
  const formatDate = (val) => {
    if (!val) return '—';
    if (typeof val === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(val)) {
      const [y, m, d] = val.split('-');
      return `${d}-${m}-${y}`;
    }
    return val;
  };

  return (
    <>
      <div className="modal-backdrop" onClick={onClose}>
        <div
          className="modal-dialog request-details-dialog animate-fade-in"
          style={{ '--modal-max-width': '820px', width: '92vw', maxHeight: '90vh' }}
          onClick={(e) => e.stopPropagation()}
        >
          {/* Header */}
          <div className="modal-header">
            <div className="flex items-center gap-2">
              <FileText size={18} color="var(--arctic-blue)" />
              <h3 className="modal-title">Request Details: {reqId}</h3>
            </div>
            <button onClick={onClose} className="modal-close-btn" aria-label="Close request details">
              <X size={20} />
            </button>
          </div>

          {/* Body */}
          <div className="modal-body request-doc-modal-body">
            {/* College Document Header */}
            <div className="doc-view-college-header">
              <img
                src={COLLEGE_LOGO}
                alt="Narasaraopeta Engineering College Logo"
                className="doc-view-college-logo"
                style={{ objectFit: 'contain' }}
              />
              <div className="doc-view-college-text">
                <h2 className="doc-view-college-name">NARASARAOPETA ENGINEERING COLLEGE</h2>
                <p className="doc-view-college-sub">
                  (Autonomous) • Approved by AICTE • Permanently Affiliated to JNTUK • Accredited by NAAC with 'A+' Grade
                </p>
                <div className="doc-view-system-title">COLLEGE DEPARTMENT SERVICES MANAGEMENT SYSTEM</div>
              </div>
            </div>

            {/* Document Title Banner */}
            <div className="doc-view-banner">
              <div className="doc-view-banner-title">
                <span>SERVICE REQUEST DOCUMENT</span>
              </div>
              <div className="doc-view-banner-meta">
                <span className="doc-view-req-badge">Request ID: <strong>{reqId}</strong></span>
                <StatusBadge status={isPending ? 'SUBMITTED' : status} />
              </div>
            </div>

            {/* SECTION 1: REQUEST INFORMATION */}
            <div className="doc-view-section">
              <div className="doc-view-section-title">1. REQUEST INFORMATION</div>
              <div className="doc-view-grid">
                <div className="doc-view-cell">
                  <span className="doc-view-label">Request ID</span>
                  <span className="doc-view-value font-mono font-semibold">{reqId}</span>
                </div>
                <div className="doc-view-cell">
                  <span className="doc-view-label">Service Category</span>
                  <span className="doc-view-value">{service}</span>
                </div>
                <div className="doc-view-cell">
                  <span className="doc-view-label">Department</span>
                  <span className="doc-view-value font-semibold">{details.department || '—'}</span>
                </div>
                <div className="doc-view-cell">
                  <span className="doc-view-label">Requested By</span>
                  <span className="doc-view-value">{details.requestedBy || `${details.department || ''} Department`}</span>
                </div>
                <div className="doc-view-cell">
                  <span className="doc-view-label">Submitted Date</span>
                  <span className="doc-view-value">
                    {details.createdAt ? details.createdAt.split('T')[0].split('-').reverse().join('-') : formatDate(details.date)}
                  </span>
                </div>
                <div className="doc-view-cell">
                  <span className="doc-view-label">Submission Status</span>
                  <div className="mt-0.5">
                    <StatusBadge status="SUBMITTED" />
                  </div>
                </div>
              </div>
            </div>

            {/* SECTION 2: SERVICE DETAILS */}
            <div className="doc-view-section">
              <div className="doc-view-section-title">2. SERVICE DETAILS — {service.toUpperCase()}</div>

              {/* SEMINAR DETAILS */}
              {(details.serviceCategory === 'SEMINAR' || service === 'Seminar Hall') && (
                <div className="doc-view-grid">
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Hall Name</span>
                    <span className="doc-view-value font-semibold">{raw.hallName || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Hall Location</span>
                    <span className="doc-view-value font-medium text-slate-200">{raw.hallLocation || raw.location || raw.hallId || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Booking Date</span>
                    <span className="doc-view-value font-semibold">{formatDate(raw.date || details.date)}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Time Slot</span>
                    <span className="doc-view-value font-semibold text-emerald-400">{raw.slot || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Booking Type</span>
                    <span className="doc-view-value text-blue-400 font-semibold">
                      {raw.bookingType ? raw.bookingType.replace('_', ' ') : 'ONE TIME'}
                    </span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Expected Participants</span>
                    <span className="doc-view-value">{raw.expectedParticipants || '—'}</span>
                  </div>

                  {(raw.seriesId || raw.occurrenceIndex || (raw.dates && raw.dates.length > 0)) && (
                    <>
                      <div className="doc-view-cell">
                        <span className="doc-view-label">Series ID</span>
                        <span className="doc-view-value font-mono text-cyan-300">{raw.seriesId || '—'}</span>
                      </div>
                      <div className="doc-view-cell">
                        <span className="doc-view-label">Occurrence</span>
                        <span className="doc-view-value font-bold text-amber-300">
                          {raw.dates && raw.dates.length > 0
                            ? `All ${raw.dates.length} Occurrences`
                            : raw.occurrenceIndex && raw.totalOccurrences
                            ? `${raw.occurrenceIndex} of ${raw.totalOccurrences}`
                            : 'Series Booking'}
                        </span>
                      </div>
                    </>
                  )}

                  {raw.startDate && raw.endDate && (
                    <div className="doc-view-cell doc-view-span-2">
                      <span className="doc-view-label">Date Range / Span</span>
                      <span className="doc-view-value">{formatDate(raw.startDate)} to {formatDate(raw.endDate)}</span>
                    </div>
                  )}

                  {raw.recurrenceDays && raw.recurrenceDays.length > 0 && (
                    <div className="doc-view-cell doc-view-span-2">
                      <span className="doc-view-label">Recurring Days</span>
                      <span className="doc-view-value">{raw.recurrenceDays.join(', ')}</span>
                    </div>
                  )}

                  {raw.dates && raw.dates.length > 0 && (
                    <div className="doc-view-cell doc-view-span-full">
                      <span className="doc-view-label">Scheduled Occurrence Dates ({raw.dates.length} Occurrences)</span>
                      <div className="doc-view-value flex flex-wrap gap-1.5 mt-1.5">
                        {raw.dates.map((d, i) => (
                          <span
                            key={d}
                            className="inline-flex items-center px-2 py-0.5 rounded text-[11px] font-mono font-medium bg-slate-900 text-cyan-300 border border-cyan-800/60"
                          >
                            #{i + 1}: {formatDate(d)}
                          </span>
                        ))}
                      </div>
                    </div>
                  )}

                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Event Title</span>
                    <span className="doc-view-value font-semibold text-white">{raw.eventTitle || '—'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Purpose of Booking</span>
                    <span className="doc-view-value">{raw.purpose || '—'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Additional Requirements</span>
                    <span className="doc-view-value">{raw.additionalRequirements || 'None'}</span>
                  </div>

                  {/* Cancellation Reason if present */}
                  {raw.cancellationReason && (
                    <div className="doc-view-cell doc-view-span-full" style={{ backgroundColor: 'rgba(239, 68, 68, 0.1)', borderColor: 'rgba(239, 68, 68, 0.3)' }}>
                      <span className="doc-view-label text-rose-300">Cancellation Info ({raw.cancellationScope || 'THIS_OCCURRENCE'})</span>
                      <span className="doc-view-value text-rose-200">
                        Requested by {raw.cancellationRequestedBy || 'Department'}: {raw.cancellationReason}
                      </span>
                    </div>
                  )}

                  {/* Reschedule Reason if present */}
                  {raw.rescheduleReason && (
                    <div className="doc-view-cell doc-view-span-full" style={{ backgroundColor: 'rgba(59, 130, 246, 0.1)', borderColor: 'rgba(59, 130, 246, 0.3)' }}>
                      <span className="doc-view-label text-blue-300">Reschedule Request Target</span>
                      <span className="doc-view-value text-blue-200">
                        Target: {raw.rescheduledHallName} on {raw.rescheduledDate} ({raw.rescheduledSlot}) • Reason: {raw.rescheduleReason}
                      </span>
                    </div>
                  )}

                  {raw.rescheduledToBookingId && (
                    <div className="doc-view-cell doc-view-span-full" style={{ backgroundColor: 'rgba(16, 185, 129, 0.1)', borderColor: 'rgba(16, 185, 129, 0.3)' }}>
                      <span className="doc-view-label text-emerald-300">Rescheduled Confirmed Reservation</span>
                      <span className="doc-view-value text-emerald-200 font-mono">
                        New Booking ID: {raw.rescheduledToBookingId}
                      </span>
                    </div>
                  )}

                  {/* Seminar Inspection Reports Section */}
                  {inspections.length > 0 && (
                    <div className="doc-view-cell doc-view-span-full space-y-3" style={{ backgroundColor: 'rgba(14, 116, 144, 0.1)', borderColor: 'rgba(14, 116, 144, 0.35)' }}>
                      <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-cyan-800/40">
                        <span className="doc-view-label text-cyan-300 font-bold tracking-wide">
                          SEMINAR INSPECTION REPORTS
                        </span>
                        <span className="text-[11px] text-slate-400">
                          {inspections.length > 1 ? `${inspections.length} Event Occurrences` : `Technician: ${inspections[0].technicianName || 'Assigned Technician'}`}
                        </span>
                      </div>

                      {inspections.map((insp, idx) => {
                        const isInspCancelled = insp.overallStatus === 'CANCELLED';
                        const preDone = !isInspCancelled && insp.preEventStatus === 'COMPLETED';
                        const postDone = !isInspCancelled && insp.postEventStatus === 'COMPLETED';

                        const preStatusLabel = isInspCancelled
                          ? 'Cancelled'
                          : insp.preEventStatus === 'COMPLETED'
                            ? 'Completed'
                            : insp.preEventStatus === 'IN_PROGRESS'
                              ? 'In Progress'
                              : 'Pending';

                        const postStatusLabel = isInspCancelled
                          ? 'Cancelled'
                          : insp.postEventStatus === 'COMPLETED'
                            ? 'Completed'
                            : insp.preEventStatus !== 'COMPLETED'
                              ? 'Locked'
                              : insp.postEventStatus === 'IN_PROGRESS'
                                ? 'In Progress'
                                : 'Pending';

                        return (
                          <div key={insp.id || idx} className="rounded-lg bg-slate-900/70 border border-slate-800 p-3 space-y-2.5">
                            {inspections.length > 1 && (
                              <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] pb-1.5 border-b border-slate-800">
                                <span className="font-semibold text-slate-200">
                                  Session #{insp.occurrenceIndex || idx + 1} • {formatDate(insp.occurrenceDate)} ({insp.slot})
                                </span>
                                <span className="text-slate-400">
                                  Technician: {insp.technicianName || 'Assigned Technician'}
                                </span>
                              </div>
                            )}

                            <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
                              {/* PRE-EVENT INSPECTION CARD */}
                              <div className="p-3 rounded-lg bg-slate-950/70 border border-slate-800/90 space-y-2">
                                <div className="flex items-center justify-between gap-2">
                                  <span className="font-bold text-cyan-300 text-[11px] tracking-wide">
                                    PRE-EVENT INSPECTION
                                  </span>
                                  <span className={`text-[10px] font-bold px-2 py-0.5 rounded border ${
                                    preDone
                                      ? 'bg-emerald-950/80 text-emerald-300 border-emerald-500/30'
                                      : isInspCancelled
                                        ? 'bg-rose-950/80 text-rose-300 border-rose-500/30'
                                        : 'bg-slate-800 text-slate-300 border-slate-700'
                                  }`}>
                                    {preStatusLabel}
                                  </span>
                                </div>
                                <div className="text-[11px] text-slate-400">
                                  Completed: <span className="text-slate-200">{preDone ? formatInspectionDateTime(insp.preEventInspection?.inspectedAt) : 'Not completed yet'}</span>
                                </div>
                                {preDone && (
                                  <div className="flex flex-wrap items-center gap-2 pt-1">
                                    <button
                                      type="button"
                                      onClick={() => setActiveInspectionModal({ inspection: insp, mode: 'VIEW_PRE' })}
                                      className="btn btn-outline btn-sm flex items-center gap-1"
                                      style={{ padding: '3px 9px', fontSize: '11px', textTransform: 'none' }}
                                    >
                                      <Eye size={12} />
                                      <span>View Report</span>
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => handleDownloadInspectionPdf(insp, 'PRE_EVENT')}
                                      disabled={downloadingReportKey === `${insp.id}-PRE_EVENT`}
                                      className="btn btn-primary btn-sm flex items-center gap-1"
                                      style={{ padding: '3px 9px', fontSize: '11px', textTransform: 'none' }}
                                    >
                                      <Download size={12} />
                                      <span>{downloadingReportKey === `${insp.id}-PRE_EVENT` ? 'Downloading...' : 'Download PDF'}</span>
                                    </button>
                                  </div>
                                )}
                              </div>

                              {/* POST-EVENT INSPECTION CARD */}
                              <div className="p-3 rounded-lg bg-slate-950/70 border border-slate-800/90 space-y-2">
                                <div className="flex items-center justify-between gap-2">
                                  <span className="font-bold text-amber-300 text-[11px] tracking-wide">
                                    POST-EVENT INSPECTION
                                  </span>
                                  <span className={`text-[10px] font-bold px-2 py-0.5 rounded border ${
                                    postDone
                                      ? 'bg-emerald-950/80 text-emerald-300 border-emerald-500/30'
                                      : isInspCancelled
                                        ? 'bg-rose-950/80 text-rose-300 border-rose-500/30'
                                        : 'bg-slate-800 text-slate-400 border-slate-700'
                                  }`}>
                                    {postStatusLabel}
                                  </span>
                                </div>
                                <div className="text-[11px] text-slate-400">
                                  Completed: <span className="text-slate-200">{postDone ? formatInspectionDateTime(insp.postEventInspection?.inspectedAt || insp.finalSummary?.completedAt) : 'Not completed yet'}</span>
                                </div>
                                {postDone && (
                                  <div className="flex flex-wrap items-center gap-2 pt-1">
                                    <button
                                      type="button"
                                      onClick={() => setActiveInspectionModal({ inspection: insp, mode: 'VIEW_POST' })}
                                      className="btn btn-outline btn-sm flex items-center gap-1"
                                      style={{ padding: '3px 9px', fontSize: '11px', textTransform: 'none' }}
                                    >
                                      <Eye size={12} />
                                      <span>View Report</span>
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => handleDownloadInspectionPdf(insp, 'POST_EVENT')}
                                      disabled={downloadingReportKey === `${insp.id}-POST_EVENT`}
                                      className="btn btn-primary btn-sm flex items-center gap-1"
                                      style={{ padding: '3px 9px', fontSize: '11px', textTransform: 'none' }}
                                    >
                                      <Download size={12} />
                                      <span>{downloadingReportKey === `${insp.id}-POST_EVENT` ? 'Downloading...' : 'Download PDF'}</span>
                                    </button>
                                  </div>
                                )}
                              </div>
                            </div>

                            {insp.finalSummary?.damageIdentified && (
                              <div className="pt-1.5 border-t border-rose-800/40 text-rose-300 text-xs">
                                <strong>Damages / Faults Noted:</strong> {insp.finalSummary.damageDescription || insp.finalSummary.technicianFinalRemarks || 'Issues identified during inspection.'}
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              )}

              {/* ACCOMMODATION DETAILS */}
              {(details.serviceCategory === 'ACCOMMODATION' || service === 'Accommodation') && (
                <div className="doc-view-grid">
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Hostel</span>
                    <span className="doc-view-value font-semibold">{raw.hostel || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Room Type</span>
                    <span className="doc-view-value">{raw.roomType || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Allocated Room ID</span>
                    <span className="doc-view-value font-mono">{raw.roomId || 'Pending Allocation'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Number of Guests</span>
                    <span className="doc-view-value font-semibold">{raw.guestsCount || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Check-in Date</span>
                    <span className="doc-view-value">{formatDate(raw.checkInDate)}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Check-out Date</span>
                    <span className="doc-view-value">{formatDate(raw.checkOutDate)}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-2">
                    <span className="doc-view-label">Faculty / Guest Name</span>
                    <span className="doc-view-value">{raw.facultyOrGuestName || 'Department Guest'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Purpose of Stay</span>
                    <span className="doc-view-value">{raw.purpose || '—'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Additional Notes</span>
                    <span className="doc-view-value">{raw.additionalNotes || 'None'}</span>
                  </div>
                </div>
              )}

              {/* TRANSPORT DETAILS */}
              {(details.serviceCategory === 'TRANSPORT' || service === 'Transport') && (
                <div className="doc-view-grid">
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Trip / Vehicle Type</span>
                    <span className="doc-view-value font-semibold">{raw.tripType || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Trip Nature</span>
                    <span className="doc-view-value">{raw.roundTrip ? 'Round Trip (Two Way)' : 'One Way Trip'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Trip Date</span>
                    <span className="doc-view-value">{formatDate(raw.tripDate || details.date)}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Passenger Count</span>
                    <span className="doc-view-value font-semibold">{raw.expectedPassengers || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Departure Time</span>
                    <span className="doc-view-value">{raw.departureTime || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Return Time</span>
                    <span className="doc-view-value">{raw.returnTime || 'N/A'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Pickup Location</span>
                    <span className="doc-view-value">{raw.pickupLocation || '—'}</span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Destination</span>
                    <span className="doc-view-value font-semibold">{raw.destination || '—'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-2">
                    <span className="doc-view-label">Allocated Vehicle</span>
                    <span className="doc-view-value">{raw.vehicleName || 'To be assigned by Transport Admin'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Purpose of Travel</span>
                    <span className="doc-view-value">{raw.purpose || '—'}</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Special Requirements</span>
                    <span className="doc-view-value">{raw.additionalNotes || 'None'}</span>
                  </div>
                </div>
              )}

              {/* STATIONERY DETAILS */}
              {(details.serviceCategory === 'STATIONERY' || service === 'Stationery') && (
                <div>
                  <div className="doc-view-grid mb-3">
                    <div className="doc-view-cell doc-view-span-full">
                      <span className="doc-view-label">Purpose of Request</span>
                      <span className="doc-view-value">{raw.purpose || '—'}</span>
                    </div>
                    {raw.additionalNotes && (
                      <div className="doc-view-cell doc-view-span-full">
                        <span className="doc-view-label">Special Notes / Instructions</span>
                        <span className="doc-view-value">{raw.additionalNotes}</span>
                      </div>
                    )}
                  </div>

                  <div className="doc-view-table-wrapper">
                    <div className="doc-view-table-title">Requested Stationery Items</div>
                    <table className="doc-view-table">
                      <thead>
                        <tr>
                          <th style={{ width: '60px', textAlign: 'center' }}>S.No.</th>
                          <th>Item Name</th>
                          <th style={{ width: '160px', textAlign: 'center' }}>Requested Quantity</th>
                          <th style={{ width: '100px', textAlign: 'center' }}>Unit</th>
                        </tr>
                      </thead>
                      <tbody>
                        {raw.itemsRequested && raw.itemsRequested.length > 0 ? (
                          raw.itemsRequested.map((item, idx) => (
                            <tr key={item.itemId || idx}>
                              <td style={{ textAlign: 'center' }}>{idx + 1}</td>
                              <td className="font-semibold text-white">{item.name}</td>
                              <td style={{ textAlign: 'center' }} className="font-mono text-cyan-300 font-bold">
                                {item.quantity}
                              </td>
                              <td style={{ textAlign: 'center' }} className="text-muted">
                                {item.unit || 'pcs'}
                              </td>
                            </tr>
                          ))
                        ) : (
                          <tr>
                            <td colSpan="4" className="text-center text-muted py-3">
                              {details.details || 'No items listed'}
                            </td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {/* SNACKS & MEALS DETAILS */}
              {(details.serviceCategory === 'MEALS' || service === 'Snacks & Meals') && (
                <div>
                  <div className="doc-view-grid mb-3">
                    <div className="doc-view-cell doc-view-span-2">
                      <span className="doc-view-label">Event / Occasion</span>
                      <span className="doc-view-value font-semibold">{raw.eventTitle || '—'}</span>
                    </div>
                    <div className="doc-view-cell">
                      <span className="doc-view-label">Event Date</span>
                      <span className="doc-view-value">
                        {raw.dates && raw.dates.length > 1
                          ? `${formatDate(raw.startDate || raw.dates[0])} to ${formatDate(raw.endDate || raw.dates[raw.dates.length - 1])} (${raw.dates.length} days)`
                          : formatDate(raw.date || details.date)}
                      </span>
                    </div>
                    <div className="doc-view-cell">
                      <span className="doc-view-label">Total Guest Count</span>
                      <span className="doc-view-value font-bold text-cyan-300">{raw.totalGuests || '—'}</span>
                    </div>
                    <div className="doc-view-cell doc-view-span-2">
                      <span className="doc-view-label">Venue / Location</span>
                      <span className="doc-view-value">{raw.venue || '—'}</span>
                    </div>
                    <div className="doc-view-cell doc-view-span-2">
                      <span className="doc-view-label">Selected Meal Types</span>
                      <span className="doc-view-value">
                        {raw.mealTypes ? raw.mealTypes.join(', ') : '—'}
                      </span>
                    </div>
                    {raw.serviceTime && (
                      <div className="doc-view-cell doc-view-span-2">
                        <span className="doc-view-label">Refreshments Service Time</span>
                        <span className="doc-view-value font-semibold text-amber-300">
                          Service: {raw.serviceTime}
                        </span>
                      </div>
                    )}
                    <div className="doc-view-cell doc-view-span-full">
                      <span className="doc-view-label">Dietary Requirements</span>
                      <span className="doc-view-value">{raw.specialRequirements || 'Standard catering required'}</span>
                    </div>
                    {raw.additionalNotes && (
                      <div className="doc-view-cell doc-view-span-full">
                        <span className="doc-view-label">Additional Instructions</span>
                        <span className="doc-view-value">{raw.additionalNotes}</span>
                      </div>
                    )}
                  </div>

                  {raw.mealItems && raw.mealItems.length > 0 && (
                    <div className="doc-view-table-wrapper">
                      <div className="doc-view-table-title">Meal Schedule & Menu Breakdown</div>
                      <table className="doc-view-table">
                        <thead>
                          <tr>
                            <th style={{ width: '50px', textAlign: 'center' }}>S.No.</th>
                            <th>Meal Type</th>
                            <th style={{ width: '90px', textAlign: 'center' }}>Guests</th>
                            <th style={{ width: '130px', textAlign: 'center' }}>Service / Time</th>
                            <th>Menu / Items Description</th>
                          </tr>
                        </thead>
                        <tbody>
                          {raw.mealItems.map((item, idx) => {
                            const isRef = item.mealType && (item.mealType.toLowerCase().includes('snack') || item.mealType.toLowerCase().includes('tea') || item.mealType.toLowerCase().includes('coffee'));
                            const displayTime = isRef && raw.serviceTime
                              ? `Service: ${raw.serviceTime}`
                              : (item.preferredTime ? ((item.preferredTime === 'FORENOON' || item.preferredTime === 'AFTERNOON') ? `Service: ${item.preferredTime}` : item.preferredTime) : 'Scheduled');

                            return (
                              <tr key={idx}>
                                <td style={{ textAlign: 'center' }}>{idx + 1}</td>
                                <td className="font-semibold text-white">{item.mealType}</td>
                                <td style={{ textAlign: 'center' }} className="font-mono text-cyan-300 font-bold">
                                  {item.guestCount || raw.totalGuests}
                                </td>
                                <td style={{ textAlign: 'center' }}>{displayTime}</td>
                                <td className="text-muted">{item.description || 'Standard College Menu'}</td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              )}
            </div>

            {/* SECTION 3: APPROVAL INFORMATION */}
            <div className="doc-view-section">
              <div className="doc-view-section-title">3. APPROVAL INFORMATION</div>
              <div className="doc-view-approval-box">
                <div className="doc-view-grid">
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Approval Status</span>
                    <div className="mt-1">
                      <StatusBadge status={status} />
                    </div>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Approved By</span>
                    <span className="doc-view-value font-semibold">
                      {details.approvedBy || (isApproved ? 'Administrative Officer' : 'Pending Administrative Review')}
                    </span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Approved Date</span>
                    <span className="doc-view-value">
                      {details.approvedAt
                        ? details.approvedAt.replace('T', ' ').substring(0, 16)
                        : (isApproved && details.createdAt ? details.createdAt.split('T')[0] : '—')}
                    </span>
                  </div>
                  <div className="doc-view-cell">
                    <span className="doc-view-label">Authority Level</span>
                    <span className="doc-view-value">Institutional Administrator</span>
                  </div>
                  <div className="doc-view-cell doc-view-span-full">
                    <span className="doc-view-label">Administrator Remarks</span>
                    <span className="doc-view-value text-slate-200">
                      {details.adminRemarks || (isApproved ? 'Approved as requested. Authorized for official service delivery.' : 'Pending administrator processing.')}
                    </span>
                  </div>
                </div>
              </div>
            </div>

            {/* SECTION 4: AUDIT LOG & STATUS HISTORY */}
            {raw.statusHistory && raw.statusHistory.length > 0 && (
              <div className="doc-view-section">
                <div className="doc-view-section-title">4. LIFECYCLE AUDIT TRAIL & STATUS HISTORY</div>
                <div className="custom-table-container" style={{ maxHeight: '200px', overflowY: 'auto' }}>
                  <table className="custom-table" style={{ fontSize: '11px' }}>
                    <thead>
                      <tr>
                        <th style={{ padding: '6px 8px' }}>Status</th>
                        <th style={{ padding: '6px 8px' }}>Action By</th>
                        <th style={{ padding: '6px 8px' }}>Timestamp</th>
                        <th style={{ padding: '6px 8px' }}>Remarks / Reason</th>
                      </tr>
                    </thead>
                    <tbody>
                      {raw.statusHistory.map((h, idx) => {
                        const rawEntryStatus = (h.status || '').toUpperCase();
                        let displayStatus = h.status;

                        if (rawEntryStatus === 'SUBMITTED') {
                          displayStatus = 'SUBMITTED';
                        } else if (
                          rawEntryStatus === 'PENDING' ||
                          rawEntryStatus === 'PENDING_AO_APPROVAL' ||
                          rawEntryStatus === 'PENDING_ADMIN_APPROVAL' ||
                          !rawEntryStatus
                        ) {
                          const comment = (h.comment || '').toLowerCase();
                          const action = (h.action || '').toLowerCase();
                          const hasSubmissionRemark =
                            comment.includes('submit') ||
                            comment.includes('submission') ||
                            comment.includes('booking created') ||
                            comment.includes('request created');
                          const hasSubmissionAction =
                            action.includes('submit') ||
                            action.includes('create');

                          if (
                            hasSubmissionRemark ||
                            hasSubmissionAction ||
                            (idx === 0 &&
                              !comment.includes('awaiting') &&
                              !comment.includes('pending approval') &&
                              !comment.includes('review') &&
                              !comment.includes('revert'))
                          ) {
                            displayStatus = 'SUBMITTED';
                          }
                        }

                        return (
                          <tr key={idx}>
                            <td style={{ padding: '6px 8px' }}>
                              <StatusBadge status={displayStatus} />
                            </td>
                            <td style={{ padding: '6px 8px', fontWeight: 600 }}>{h.actor || 'System'}</td>
                            <td style={{ padding: '6px 8px', fontFamily: 'monospace' }}>
                              {h.timestamp ? h.timestamp.replace('T', ' ').substring(0, 16) : '—'}
                            </td>
                            <td style={{ padding: '6px 8px' }}>{h.comment || '—'}</td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </div>
            )}

            {/* Non-approved informative note */}
            {!isApproved && (
              <div className="doc-view-non-approved-notice">
                <Clock size={18} color="var(--warning)" />
                <div>
                  <div className="font-semibold text-warning">Awaiting Administrative Approval</div>
                  <div className="text-xs text-muted">
                    This request was submitted on {details.createdAt ? details.createdAt.split('T')[0] : 'record'} and is currently pending administrative review. You can preview or download the submitted requisition document below.
                  </div>
                </div>
              </div>
            )}
          </div>

          {/* Footer Actions */}
          <div className="modal-footer request-details-footer">
            <div className="flex items-center gap-2 mr-auto request-doc-footer-meta">
              <span className="text-xs text-muted">Document:</span>
              <span className="text-xs font-mono text-cyan-300">{getCleanFilename()}</span>
            </div>

            <div className="request-details-footer-actions flex items-center gap-2">
              {isCancellable && (isAOAdmin || !!onCancelRequest) && (
                <button
                  type="button"
                  onClick={() => {
                    if (onCancelRequest) {
                      onCancelRequest(details);
                    } else {
                      setShowCancelModal(true);
                    }
                  }}
                  className="btn btn-danger flex items-center gap-1.5"
                  id="btn-cancel-approved-details"
                  title="Cancel Approved Request (AO Admin)"
                >
                  <Ban size={15} />
                  <span>Cancel Request</span>
                </button>
              )}

              <button
                onClick={handleOpenPreview}
                className="btn btn-outline flex items-center gap-2"
                id="btn-preview-pdf-details"
              >
                <Eye size={16} />
                <span>Preview PDF</span>
              </button>

              <button
                onClick={handleDownloadPdf}
                disabled={downloading}
                className="btn btn-primary flex items-center gap-2"
                id="btn-download-pdf-details"
              >
                {downloading ? (
                  <>
                    <Loader2 className="animate-spin" size={16} />
                    <span>Generating PDF...</span>
                  </>
                ) : (
                  <>
                    <Download size={16} />
                    <span>Download PDF</span>
                  </>
                )}
              </button>

              <button onClick={onClose} className="btn btn-outline" id="btn-close-details">
                Close
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Cancel Confirmation Dialog */}
      {showCancelModal && (
        <CancelApprovedModal
          isOpen={true}
          onClose={() => setShowCancelModal(false)}
          targetRequest={details}
          onSuccess={(updated) => {
            setDetails(prev => ({
              ...prev,
              status: 'CANCELLED',
              cancellationReason: updated?.cancellationReason || 'Cancelled by AO Administrator'
            }));
            setShowCancelModal(false);
            if (onRefresh) onRefresh();
          }}
        />
      )}

      {/* Actual PDF Preview Modal */}
      {showPreviewModal && (
        <PdfPreviewModal
          isOpen={showPreviewModal}
          onClose={() => setShowPreviewModal(false)}
          requestId={reqId}
          service={service}
          existingBlob={cachedPdfBlob}
        />
      )}

      {/* Seminar Inspection Report View Modal */}
      {activeInspectionModal && (
        <SeminarInspectionModal
          isOpen={true}
          onClose={() => setActiveInspectionModal(null)}
          inspection={activeInspectionModal.inspection}
          mode={activeInspectionModal.mode}
        />
      )}
    </>
  );
};

export default RequestDetailsModal;
