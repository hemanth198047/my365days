import type { Purchase } from 'expo-iap';
import { useEffect, useState } from 'react';
import { Platform } from 'react-native';
import { get, request } from '../api';
import { Button, Card, Line, Screen, useData } from '../ui';

const apple = Platform.OS === 'ios';
/** Loaded only when a purchase screen is used, so the rest of the app runs without the store's native module. */
const iap = () => require('expo-iap') as typeof import('expo-iap');

/** The server checks every purchase with the store before the plan changes; the transaction is closed only after that. */
async function confirm(p: Purchase) {
  const reference = apple ? p.id : p.purchaseToken;
  if (!reference) throw new Error('The store sent no purchase reference');
  const result = await request<{ plan: string }>(`/billing/store/${apple ? 'APPLE' : 'GOOGLE'}`, { reference });
  await iap().finishTransaction({ purchase: p, isConsumable: false });
  return result.plan;
}

/** Renewals are reported by the store to the phone, so what is owned is checked again whenever the app starts. */
export async function syncPurchases() {
  try {
    const setup = (await get<{ apple: boolean; google: boolean }>('/billing/store')).data;
    if (!(apple ? setup.apple : setup.google)) return;
    const store = iap();
    await store.initConnection();
    for (const p of await store.getAvailablePurchases()) await confirm(p).catch(() => {});
  } catch {
    // Offline, or a build without the store module. The Restore button reports problems.
  }
}

export default function Upgrade() {
  const setup = useData<{ apple: boolean; google: boolean; products: string[] }>('/billing/store');
  const ready = !!setup.data && (apple ? setup.data.apple : setup.data.google);
  const skus = setup.data?.products.join(',') ?? '';
  const [products, setProducts] = useState<any[]>([]);
  const [message, setMessage] = useState('');

  useEffect(() => {
    if (!ready) return;
    let store: typeof import('expo-iap');
    try { store = iap(); } catch { setMessage('Purchases need the store build of this app.'); return; }
    const { endConnection, fetchProducts, initConnection, purchaseErrorListener, purchaseUpdatedListener } = store;
    const done = purchaseUpdatedListener((p) => { confirm(p).then((plan) => setMessage(`Your ${plan.toLowerCase()} plan is active.`), (e) => setMessage(e.message)); });
    const failed = purchaseErrorListener((e) => setMessage(e.message));
    initConnection()
      .then(() => fetchProducts({ skus: skus.split(','), type: 'subs' }))
      .then((list) => setProducts((list ?? []) as any[]), (e) => setMessage(e.message));
    return () => { done.remove(); failed.remove(); endConnection(); };
  }, [ready, skus]);

  const buy = (product: any) => {
    setMessage('');
    const offers = (product.subscriptionOffers ?? []).filter((o: any) => o.offerTokenAndroid).map((o: any) => ({ sku: product.id, offerToken: o.offerTokenAndroid }));
    iap().requestPurchase({ type: 'subs', request: { apple: { sku: product.id }, google: { skus: [product.id], subscriptionOffers: offers.slice(0, 1) } } })
      .catch((e) => setMessage(e.message));
  };
  const restore = async () => {
    setMessage('');
    try {
      const owned = await iap().getAvailablePurchases();
      if (!owned.length) return setMessage('No purchases to restore.');
      for (const p of owned) setMessage(`Restored your ${(await confirm(p)).toLowerCase()} plan.`);
    } catch (e) {
      setMessage((e as Error).message);
    }
  };

  return (
    <Screen title="Plan and purchases" note={setup.note}>
      {!!message && <Line muted>{message}</Line>}
      {setup.data && !ready && <Line muted>In-app purchases are not set up on this server.</Line>}
      {ready && <>
        {products.map((p) => <Card key={p.id}>
          <Line>{p.title}</Line>
          <Line muted>{p.description}</Line>
          <Button label={`Subscribe ${p.displayPrice}`} onPress={() => buy(p)} />
        </Card>)}
        <Button label="Restore purchases" quiet onPress={restore} />
        <Line muted>Manage or cancel a subscription in your store account.</Line>
      </>}
    </Screen>
  );
}
