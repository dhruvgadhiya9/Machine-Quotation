import React from 'react';
import { StatusBar, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { AuthProvider, useAuth } from './src/auth/AuthContext';
import { Navigator, type Route } from './src/nav/Navigator';
import { Loading } from './src/ui/components';
import { colors } from './src/ui/theme';
import { LoginScreen } from './src/screens/LoginScreen';
import { DashboardScreen } from './src/screens/DashboardScreen';
import { QuotationListScreen } from './src/screens/QuotationListScreen';
import { QuotationDetailScreen } from './src/screens/QuotationDetailScreen';
import { QuotationBuilderScreen } from './src/screens/QuotationBuilderScreen';
import { ApprovalsScreen } from './src/screens/ApprovalsScreen';
import { CustomerDetailScreen, CustomerFormScreen, CustomerListScreen } from './src/screens/CustomerScreens';
import { MachineDetailScreen, MachineListScreen } from './src/screens/MachineScreens';
import { MoreScreen } from './src/screens/MoreScreen';

function render(r: Route): React.ReactNode {
  switch (r.name) {
    case 'Dashboard': return <DashboardScreen />;
    case 'Quotations': return <QuotationListScreen />;
    case 'QuotationDetail': return <QuotationDetailScreen id={r.id} />;
    case 'QuotationBuilder': return <QuotationBuilderScreen id={r.id} customerId={r.customerId} />;
    case 'Approvals': return <ApprovalsScreen />;
    case 'Customers': return <CustomerListScreen />;
    case 'CustomerDetail': return <CustomerDetailScreen id={r.id} />;
    case 'CustomerForm': return <CustomerFormScreen />;
    case 'Machines': return <MachineListScreen />;
    case 'MachineDetail': return <MachineDetailScreen id={r.id} />;
    case 'More': return <MoreScreen />;
  }
}

function title(r: Route): string {
  switch (r.name) {
    case 'Dashboard': return 'TextileQuote';
    case 'QuotationDetail': return 'Quotation';
    case 'QuotationBuilder': return r.id ? 'Edit draft' : 'New quotation';
    case 'CustomerDetail': return 'Customer';
    case 'CustomerForm': return 'New customer';
    case 'MachineDetail': return 'Machine';
    case 'More': return 'Account';
    default: return r.name;
  }
}

function Root() {
  const { user, loading, can } = useAuth();
  if (loading) return <Loading />;
  if (!user) return <LoginScreen />;
  return (
    <Navigator
      key={user.id}
      render={render}
      title={title}
      tabs={[
        { key: 'home', label: 'Home', visible: true },
        { key: 'quotations', label: 'Quotations', visible: can('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS') },
        { key: 'customers', label: 'Customers', visible: can('VIEW_CUSTOMERS') },
        { key: 'machines', label: 'Machines', visible: can('VIEW_MACHINES') },
        { key: 'more', label: 'Account', visible: true },
      ]}
    />
  );
}

export default function App() {
  return (
    <SafeAreaProvider>
      <StatusBar barStyle="light-content" />
      <View style={{ flex: 1, backgroundColor: colors.background }}>
        <AuthProvider>
          <Root />
        </AuthProvider>
      </View>
    </SafeAreaProvider>
  );
}
