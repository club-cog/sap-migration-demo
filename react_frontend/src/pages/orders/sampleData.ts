import idocSegments from '../../../../java_target/src/main/resources/demo-data/idoc-segments.json';
import orderSyncMessages from '../../../../java_target/src/main/resources/demo-data/order-sync-messages.json';

export const SAMPLE_ORDER_BATCH = JSON.stringify(orderSyncMessages, null, 2);
export const SAMPLE_IDOC_SEGMENTS = JSON.stringify(idocSegments, null, 2);
